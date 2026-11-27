package vn.radartygia.costprice.dto;

import java.time.LocalDate;

/** Optional filters: currency and inclusive data-date range. */
public record CostPriceSearchCriteria(String baseCurrency, LocalDate from, LocalDate to) {
}
