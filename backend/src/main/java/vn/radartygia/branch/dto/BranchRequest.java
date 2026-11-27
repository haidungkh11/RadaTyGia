package vn.radartygia.branch.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import vn.radartygia.branch.entity.BranchStatus;
import vn.radartygia.branch.entity.Region;

/** Create / update a branch. {@code version} is required on update (optimistic locking). */
public record BranchRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9_-]{2,20}$",
                message = "2-20 ký tự: chữ, số, gạch dưới hoặc gạch ngang") String code,
        @NotBlank @Size(max = 150) String name,
        Region region,
        @NotNull BranchStatus status,
        Long version) {
}
