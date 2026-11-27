package vn.radartygia.costprice.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record BulkDeleteRequest(@NotEmpty @Size(max = 100) Set<@NotNull Long> ids) {
}
