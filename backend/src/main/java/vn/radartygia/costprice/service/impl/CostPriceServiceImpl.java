package vn.radartygia.costprice.service.impl;

import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.radartygia.audit.entity.AuditAction;
import vn.radartygia.audit.service.AuditService;
import vn.radartygia.costprice.dto.CostPriceRequest;
import vn.radartygia.costprice.dto.CostPriceResponse;
import vn.radartygia.costprice.dto.CostPriceSearchCriteria;
import vn.radartygia.costprice.entity.CostPrice;
import vn.radartygia.costprice.repository.CostPriceRepository;
import vn.radartygia.costprice.service.CostPriceService;
import vn.radartygia.shared.web.ApiException;
import vn.radartygia.shared.web.PageResponse;

@Service
public class CostPriceServiceImpl implements CostPriceService {

    private static final String TARGET = "COST_PRICE";
    private static final String QUOTE = CostPrice.QUOTE_CURRENCY;

    private final CostPriceRepository repository;
    private final AuditService auditService;

    public CostPriceServiceImpl(CostPriceRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CostPriceResponse> search(CostPriceSearchCriteria criteria, Pageable pageable) {
        if (criteria.from() != null && criteria.to() != null && criteria.from().isAfter(criteria.to())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "Từ ngày phải trước hoặc bằng đến ngày.");
        }
        return PageResponse.from(repository.findAll(matching(criteria), pageable), CostPriceResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public CostPriceResponse get(Long id) {
        return CostPriceResponse.from(load(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> currencies() {
        return repository.findBaseCurrencies(QUOTE);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CostPriceResponse> findForDate(String baseCurrency, LocalDate dataDate) {
        return repository.findByBaseCurrencyAndQuoteCurrencyAndDataDate(baseCurrency.toUpperCase(Locale.ROOT), QUOTE, dataDate)
                .map(CostPriceResponse::from);
    }

    @Override
    @Transactional
    public CostPriceResponse create(CostPriceRequest request) {
        Values v = validate(request);
        if (repository.existsByBaseCurrencyAndQuoteCurrencyAndDataDate(v.currency, QUOTE, request.dataDate())) {
            throw duplicate(v.currency, request);
        }
        CostPrice saved = repository.saveAndFlush(new CostPrice(v.currency, request.dataDate(), v.buy, v.sell));
        auditService.record(AuditAction.COST_PRICE_CREATED, TARGET, String.valueOf(saved.getId()), label(saved),
                saved.summary());
        return CostPriceResponse.from(saved);
    }

    @Override
    @Transactional
    public CostPriceResponse update(Long id, CostPriceRequest request) {
        CostPrice entity = load(id);
        if (request.version() == null || request.version() != entity.getVersion()) {
            throw new ApiException(HttpStatus.CONFLICT, "COST_PRICE_STALE",
                    "Bản ghi đã được người khác cập nhật. Vui lòng tải lại rồi thử lại.");
        }
        Values v = validate(request);
        if (repository.existsByBaseCurrencyAndQuoteCurrencyAndDataDateAndIdNot(v.currency, QUOTE, request.dataDate(), id)) {
            throw duplicate(v.currency, request);
        }
        String before = entity.summary();
        entity.update(v.currency, request.dataDate(), v.buy, v.sell);
        repository.flush();
        auditService.record(AuditAction.COST_PRICE_UPDATED, TARGET, String.valueOf(id), label(entity),
                before + " → " + entity.summary());
        return CostPriceResponse.from(entity);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        CostPrice entity = load(id);
        remove(entity);
    }

    @Override
    @Transactional
    public int deleteAll(Set<Long> ids) {
        List<CostPrice> found = repository.findAllById(ids);
        found.forEach(this::remove);
        return found.size();
    }

    private void remove(CostPrice entity) {
        auditService.record(AuditAction.COST_PRICE_DELETED, TARGET, String.valueOf(entity.getId()), label(entity),
                entity.summary());
        repository.delete(entity);
    }

    private record Values(String currency, BigDecimal buy, BigDecimal sell) {
    }

    /** Domain validation beyond Bean Validation: ISO 4217 currency, not VND, positive prices, sell >= buy. */
    private static Values validate(CostPriceRequest request) {
        String currency = request.baseCurrency().strip().toUpperCase(Locale.ROOT);
        if (!isIsoCurrency(currency)) {
            throw badRequest("INVALID_CURRENCY", "Mã ngoại tệ không hợp lệ theo ISO 4217.");
        }
        if (QUOTE.equals(currency)) {
            throw badRequest("INVALID_CURRENCY", "Ngoại tệ phải khác VND (giá tính bằng VND).");
        }
        BigDecimal buy = new BigDecimal(request.bankBuyPrice());
        BigDecimal sell = new BigDecimal(request.bankSellPrice());
        if (buy.signum() <= 0 || sell.signum() <= 0) {
            throw badRequest("INVALID_PRICE", "Giá phải lớn hơn 0.");
        }
        if (sell.compareTo(buy) < 0) {
            throw badRequest("SELL_BELOW_BUY", "Giá ngân hàng bán phải lớn hơn hoặc bằng giá ngân hàng mua.");
        }
        return new Values(currency, buy, sell);
    }

    private static boolean isIsoCurrency(String code) {
        try {
            Currency.getInstance(code);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static Specification<CostPrice> matching(CostPriceSearchCriteria c) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (c.baseCurrency() != null && !c.baseCurrency().isBlank()) {
                predicates.add(cb.equal(root.get("baseCurrency"), c.baseCurrency().strip().toUpperCase(Locale.ROOT)));
            }
            if (c.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("dataDate"), c.from()));
            }
            if (c.to() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("dataDate"), c.to()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private CostPrice load(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "COST_PRICE_NOT_FOUND", "Không tìm thấy bản ghi giá vốn."));
    }

    private static String label(CostPrice c) {
        return c.getBaseCurrency() + "/" + c.getQuoteCurrency() + " " + c.getDataDate();
    }

    private static ApiException duplicate(String currency, CostPriceRequest request) {
        return new ApiException(HttpStatus.CONFLICT, "COST_PRICE_DUPLICATE",
                "Đã có giá vốn " + currency + "/" + QUOTE + " cho ngày " + request.dataDate() + ". Hãy cập nhật bản ghi đó.");
    }

    private static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }
}
