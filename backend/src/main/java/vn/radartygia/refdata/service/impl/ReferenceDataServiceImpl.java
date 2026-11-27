package vn.radartygia.refdata.service.impl;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.radartygia.audit.entity.AuditAction;
import vn.radartygia.audit.service.AuditService;
import vn.radartygia.pricing.domain.RateComparison.ListedRate;
import vn.radartygia.refdata.dto.HolidayRequest;
import vn.radartygia.refdata.dto.HolidayResponse;
import vn.radartygia.refdata.entity.MarketHoliday;
import vn.radartygia.refdata.repository.ListedRateRepository;
import vn.radartygia.refdata.repository.MarketHolidayRepository;
import vn.radartygia.refdata.service.ReferenceDataService;
import vn.radartygia.shared.web.ApiException;

@Service
public class ReferenceDataServiceImpl implements ReferenceDataService {

    private static final String TARGET = "HOLIDAY";

    private final MarketHolidayRepository holidays;
    private final ListedRateRepository listedRates;
    private final AuditService auditService;

    public ReferenceDataServiceImpl(MarketHolidayRepository holidays, ListedRateRepository listedRates,
            AuditService auditService) {
        this.holidays = holidays;
        this.listedRates = listedRates;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<HolidayResponse> holidays(int year) {
        return holidays.findByHolidayDateBetweenOrderByHolidayDateAscMarketAsc(LocalDate.of(year, 1, 1),
                LocalDate.of(year, 12, 31)).stream().map(HolidayResponse::from).toList();
    }

    @Override
    @Transactional
    public HolidayResponse createHoliday(HolidayRequest request) {
        if (holidays.existsByHolidayDateAndMarket(request.date(), request.market())) {
            throw new ApiException(HttpStatus.CONFLICT, "HOLIDAY_DUPLICATE",
                    "Ngày " + request.date() + " đã là ngày nghỉ của thị trường " + request.market() + ".");
        }
        String note = request.note() == null || request.note().isBlank() ? null : request.note().strip();
        MarketHoliday saved = holidays.saveAndFlush(new MarketHoliday(request.date(), request.market(), note));
        auditService.record(AuditAction.HOLIDAY_CREATED, TARGET, String.valueOf(saved.getId()), label(saved),
                note);
        return HolidayResponse.from(saved);
    }

    @Override
    @Transactional
    public void deleteHoliday(Long id) {
        MarketHoliday h = holidays.findById(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "HOLIDAY_NOT_FOUND", "Không tìm thấy ngày nghỉ."));
        auditService.record(AuditAction.HOLIDAY_DELETED, TARGET, String.valueOf(id), label(h), h.getNote());
        holidays.delete(h);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<LocalDate> holidayDates() {
        return holidays.findAll().stream().map(MarketHoliday::getHolidayDate).collect(Collectors.toSet());
    }

    @Override
    @Transactional(readOnly = true)
    public NavigableMap<LocalDate, ListedRate> listedRates(String currency) {
        NavigableMap<LocalDate, ListedRate> map = new TreeMap<>();
        listedRates.findByCurrencyOrderByRateDateAsc(currency.toUpperCase(Locale.ROOT))
                .forEach(r -> map.put(r.getRateDate(), new ListedRate(r.getBankBuy(), r.getBankSell())));
        return map;
    }

    private static String label(MarketHoliday h) {
        return h.getHolidayDate() + " " + h.getMarket();
    }
}
