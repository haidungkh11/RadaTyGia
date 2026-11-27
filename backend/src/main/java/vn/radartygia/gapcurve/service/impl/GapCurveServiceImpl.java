package vn.radartygia.gapcurve.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.radartygia.audit.entity.AuditAction;
import vn.radartygia.audit.service.AuditService;
import vn.radartygia.costprice.service.CostPriceService;
import vn.radartygia.gapcurve.dto.CreateGapCurveRequest;
import vn.radartygia.gapcurve.dto.GapCurveDetail;
import vn.radartygia.gapcurve.dto.GapCurveSeries;
import vn.radartygia.gapcurve.dto.GapCurveSeriesPoint;
import vn.radartygia.gapcurve.dto.GapCurveSummary;
import vn.radartygia.gapcurve.dto.GapDeltaResponse;
import vn.radartygia.gapcurve.dto.GapRowInput;
import vn.radartygia.gapcurve.dto.GapRowResponse;
import vn.radartygia.gapcurve.dto.SpotSuggestion;
import vn.radartygia.gapcurve.entity.Basis;
import vn.radartygia.gapcurve.entity.GapCurvePoint;
import vn.radartygia.gapcurve.entity.GapCurveVersion;
import vn.radartygia.gapcurve.entity.Tenor;
import vn.radartygia.gapcurve.repository.GapCurvePointRepository;
import vn.radartygia.gapcurve.repository.GapCurveVersionRepository;
import vn.radartygia.gapcurve.service.GapCurveService;
import vn.radartygia.gapcurve.service.GapMath;
import vn.radartygia.shared.web.ApiException;
import vn.radartygia.shared.web.ApiException.FieldError;
import vn.radartygia.shared.web.PageResponse;

@Service
public class GapCurveServiceImpl implements GapCurveService {

    /** Serializes concurrent publications so the "based on" check cannot race. */
    private static final long PUBLISH_LOCK_KEY = 7_262_100L;
    private static final BigDecimal MAX_ABS_GAP = new BigDecimal("100");

    private final GapCurveVersionRepository repository;
    private final GapCurvePointRepository pointRepository;
    private final CostPriceService costPriceService;
    private final AuditService auditService;
    private final JdbcTemplate jdbcTemplate;

    public GapCurveServiceImpl(GapCurveVersionRepository repository, GapCurvePointRepository pointRepository,
            CostPriceService costPriceService, AuditService auditService, JdbcTemplate jdbcTemplate) {
        this.repository = repository;
        this.pointRepository = pointRepository;
        this.costPriceService = costPriceService;
        this.auditService = auditService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GapCurveDetail> current() {
        return repository.findFirstByOrderByDataDateDescIdDesc()
                .map(v -> toDetail(v, repository.findPrevious(v).orElse(null), true));
    }

    @Override
    @Transactional(readOnly = true)
    public GapCurveDetail get(Long id) {
        GapCurveVersion v = repository.findWithPoints(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "GAP_CURVE_NOT_FOUND", "Không tìm thấy phiên đường cong gap."));
        Long effectiveId = repository.findFirstByOrderByDataDateDescIdDesc().map(GapCurveVersion::getId).orElse(null);
        return toDetail(v, repository.findPrevious(v).orElse(null), Objects.equals(effectiveId, v.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<GapCurveSummary> history(Pageable pageable) {
        return PageResponse.from(repository.findAllByOrderByDataDateDescIdDesc(pageable), GapCurveSummary::from);
    }

    @Override
    @Transactional(readOnly = true)
    public GapCurveSeries series(String tenorCode, LocalDate from, LocalDate to) {
        Tenor tenor = Tenor.fromCode(tenorCode).orElseThrow(() ->
                new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TENOR", "Kỳ hạn không hợp lệ."));
        if (from.isAfter(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "Từ ngày phải trước hoặc bằng đến ngày.");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_SERIES_DAYS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "DATE_RANGE_TOO_LONG",
                    "Khoảng ngày tối đa là " + MAX_SERIES_DAYS + " ngày.");
        }
        List<GapCurvePoint> daily = pointRepository.findDailySeries(tenor.code(), from, to);
        GapCurvePoint previous = pointRepository.findLatestBefore(tenor.code(), from, PageRequest.of(0, 1))
                .stream().findFirst().orElse(null);
        List<GapCurveSeriesPoint> points = new ArrayList<>(daily.size());
        for (GapCurvePoint p : daily) {
            GapCurveVersion v = p.getVersion();
            points.add(new GapCurveSeriesPoint(v.getDataDate(), v.getId(),
                    v.getSpotBuy().toPlainString(), v.getSpotSell().toPlainString(),
                    p.getGapBuy().toPlainString(), p.getGapSell().toPlainString(),
                    p.getPointBuy().toPlainString(), p.getPointSell().toPlainString(),
                    previous == null ? null : GapDeltaResponse.from(GapMath.delta(p.getGapBuy(), previous.getGapBuy())),
                    previous == null ? null
                            : GapDeltaResponse.from(GapMath.delta(p.getGapSell(), previous.getGapSell()))));
            previous = p;
        }
        return new GapCurveSeries(tenor.code(), tenor.days(), from, to, points);
    }

    @Override
    @Transactional
    public GapCurveDetail create(CreateGapCurveRequest request) {
        jdbcTemplate.execute("select pg_advisory_xact_lock(" + PUBLISH_LOCK_KEY + ")");
        GapCurveVersion current = repository.findFirstByOrderByDataDateDescIdDesc().orElse(null);
        Long currentId = current == null ? null : current.getId();
        if (!Objects.equals(currentId, request.basedOnVersionId())) {
            throw new ApiException(HttpStatus.CONFLICT, "GAP_CURVE_STALE",
                    "Đã có phiên mới hơn được cập nhật. Vui lòng tải lại bảng rồi kiểm tra Δ trước khi cập nhật.");
        }
        if (current != null && request.dataDate().isBefore(current.getDataDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "DATE_BEFORE_EFFECTIVE",
                    "Ngày dữ liệu không được trước ngày của bảng đang hiệu lực (" + current.getDataDate() + ").");
        }
        BigDecimal spotBuy = new BigDecimal(request.spotBuy());
        BigDecimal spotSell = new BigDecimal(request.spotSell());
        if (spotBuy.signum() <= 0 || spotSell.compareTo(spotBuy) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SPOT", "Spot phải lớn hơn 0 và spot bán ≥ spot mua.");
        }

        List<FieldError> errors = new ArrayList<>();
        Map<Tenor, GapRowInput> byTenor = indexRows(request.rows(), errors);
        GapCurveVersion version = new GapCurveVersion(request.dataDate(),
                spotBuy.setScale(6, RoundingMode.UNNECESSARY), spotSell.setScale(6, RoundingMode.UNNECESSARY));
        for (Tenor tenor : Tenor.values()) {
            GapRowInput row = byTenor.get(tenor);
            if (row == null) {
                continue;
            }
            Side buy = side(tenor, "mua", row.buyBasis(), row.gapBuy(), row.pointBuy(), spotBuy, errors);
            Side sell = side(tenor, "bán", row.sellBasis(), row.gapSell(), row.pointSell(), spotSell, errors);
            if (buy != null && sell != null) {
                version.addPoint(new GapCurvePoint(tenor, buy.gap, sell.gap, buy.point, sell.point,
                        row.buyBasis(), row.sellBasis()));
            }
        }
        if (!errors.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "GAP_CURVE_INVALID", "Bảng gap chưa hợp lệ.", errors);
        }

        GapCurveVersion saved = repository.saveAndFlush(version);
        GapCurveDetail detail = toDetail(saved, current, true);
        long changed = detail.rows().stream()
                .filter(r -> r.deltaBuy() == null || !"0".equals(r.deltaBuy().bp()) || !"0".equals(r.deltaSell().bp()))
                .count();
        auditService.record(AuditAction.GAP_CURVE_UPDATED, "GAP_CURVE", String.valueOf(saved.getId()),
                "USD/VND " + saved.getDataDate(),
                "Spot mua " + saved.getSpotBuy().toPlainString() + ", bán " + saved.getSpotSell().toPlainString()
                        + "; " + changed + "/10 kỳ hạn thay đổi so với phiên trước"
                        + (current == null ? " (phiên đầu tiên)" : " #" + current.getId()));
        return detail;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SpotSuggestion> spotSuggestion(LocalDate dataDate) {
        return costPriceService.findForDate(GapCurveVersion.BASE_CURRENCY, dataDate)
                .map(c -> new SpotSuggestion(dataDate, c.bankBuyPrice(), c.bankSellPrice(), "COST_PRICE"));
    }

    // ---------------------------------------------------------------- helpers

    private record Side(BigDecimal gap, BigDecimal point) {
    }

    private static Map<Tenor, GapRowInput> indexRows(List<GapRowInput> rows, List<FieldError> errors) {
        Map<Tenor, GapRowInput> byTenor = new EnumMap<>(Tenor.class);
        for (GapRowInput row : rows) {
            Optional<Tenor> tenor = Tenor.fromCode(row.tenor());
            if (tenor.isEmpty()) {
                errors.add(new FieldError(row.tenor(), "Kỳ hạn không hợp lệ."));
            } else if (byTenor.putIfAbsent(tenor.get(), row) != null) {
                errors.add(new FieldError(tenor.get().code(), "Kỳ hạn bị lặp."));
            }
        }
        for (Tenor t : Tenor.values()) {
            if (!byTenor.containsKey(t)) {
                errors.add(new FieldError(t.code(), "Thiếu kỳ hạn."));
            }
        }
        return byTenor;
    }

    /** Takes the entered value (per basis) and derives the other one from spot. */
    private static Side side(Tenor tenor, String sideName, Basis basis, String gap, String point, BigDecimal spot,
            List<FieldError> errors) {
        String field = tenor.code() + "." + (basis == Basis.GAP ? "gap" : "diem") + "_" + sideName;
        if (basis == Basis.GAP) {
            if (gap == null || gap.isBlank()) {
                errors.add(new FieldError(field, "Thiếu gap " + sideName + " cho kỳ hạn " + tenor.code() + "."));
                return null;
            }
            BigDecimal g = new BigDecimal(gap).setScale(GapMath.GAP_SCALE, RoundingMode.UNNECESSARY);
            if (g.abs().compareTo(MAX_ABS_GAP) > 0) {
                errors.add(new FieldError(field, "Gap phải trong khoảng ±100 %/năm."));
                return null;
            }
            return new Side(g, GapMath.pointsFromGap(spot, g, tenor.days()));
        }
        if (point == null || point.isBlank()) {
            errors.add(new FieldError(field, "Thiếu điểm " + sideName + " cho kỳ hạn " + tenor.code() + "."));
            return null;
        }
        BigDecimal p = new BigDecimal(point);
        BigDecimal g = GapMath.gapFromPoints(spot, p, tenor.days());
        if (g.abs().compareTo(MAX_ABS_GAP) > 0) {
            errors.add(new FieldError(field, "Điểm quá lớn so với spot (gap vượt ±100 %/năm)."));
            return null;
        }
        return new Side(g, p);
    }

    private static GapCurveDetail toDetail(GapCurveVersion v, GapCurveVersion previous, boolean effective) {
        Map<String, GapCurvePoint> prev = previous == null ? Map.of()
                : previous.getPoints().stream().collect(Collectors.toMap(GapCurvePoint::getTenor, Function.identity()));
        List<GapRowResponse> rows = v.getPoints().stream().map(p -> {
            GapCurvePoint before = prev.get(p.getTenor());
            return new GapRowResponse(p.getTenor(), p.getDays(),
                    p.getGapBuy().toPlainString(), p.getGapSell().toPlainString(),
                    p.getPointBuy().toPlainString(), p.getPointSell().toPlainString(),
                    p.getBuyBasis(), p.getSellBasis(),
                    before == null ? null : GapDeltaResponse.from(GapMath.delta(p.getGapBuy(), before.getGapBuy())),
                    before == null ? null : GapDeltaResponse.from(GapMath.delta(p.getGapSell(), before.getGapSell())));
        }).toList();
        return new GapCurveDetail(GapCurveSummary.from(v), previous == null ? null : GapCurveSummary.from(previous),
                effective, rows);
    }
}
