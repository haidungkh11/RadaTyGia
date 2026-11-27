package vn.radartygia.gapcurve.dto;

import java.time.LocalDate;
import java.util.List;

/** Parsed import file: fills the on-screen draft only; nothing is saved until the user presses "Cập nhật". */
public record GapCurveDraft(LocalDate dataDate, String spotBuy, String spotSell, List<GapRowInput> rows) {
}
