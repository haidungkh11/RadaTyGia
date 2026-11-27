package vn.radartygia.refdata.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import vn.radartygia.refdata.entity.Market;

public record HolidayRequest(@NotNull LocalDate date, @NotNull Market market, @Size(max = 200) String note) {
}
