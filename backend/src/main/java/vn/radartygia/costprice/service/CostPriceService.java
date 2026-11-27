package vn.radartygia.costprice.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import vn.radartygia.costprice.dto.CostPriceRequest;
import vn.radartygia.costprice.dto.CostPriceResponse;
import vn.radartygia.costprice.dto.CostPriceSearchCriteria;
import vn.radartygia.shared.web.PageResponse;

public interface CostPriceService {

    PageResponse<CostPriceResponse> search(CostPriceSearchCriteria criteria, Pageable pageable);

    CostPriceResponse get(Long id);

    /** Base currencies that have at least one cost price (quote VND), alphabetically. */
    List<String> currencies();

    /** The cost price of a currency (quote VND) for a data date, if one was entered. */
    Optional<CostPriceResponse> findForDate(String baseCurrency, LocalDate dataDate);

    /** Rejects a second record for the same currency and data date (409 COST_PRICE_DUPLICATE). */
    CostPriceResponse create(CostPriceRequest request);

    /** Requires the current {@code version}; a stale version fails with 409 COST_PRICE_STALE. */
    CostPriceResponse update(Long id, CostPriceRequest request);

    /** Hard delete, recorded in the audit log with the deleted values. */
    void delete(Long id);

    /** Deletes the existing records among {@code ids}; returns how many were deleted. */
    int deleteAll(Set<Long> ids);
}
