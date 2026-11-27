package vn.radartygia.gapcurve.dto;

import java.time.LocalDate;

/** Spot proposal for a data date, taken from the USD/VND cost price (bảng giá vốn) of that date. */
public record SpotSuggestion(LocalDate dataDate, String spotBuy, String spotSell, String source) {
}
