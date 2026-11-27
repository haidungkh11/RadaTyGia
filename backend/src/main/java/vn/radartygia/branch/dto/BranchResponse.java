package vn.radartygia.branch.dto;

import java.time.Instant;
import vn.radartygia.branch.entity.Branch;
import vn.radartygia.branch.entity.BranchStatus;
import vn.radartygia.branch.entity.Region;

public record BranchResponse(Long id, String code, String name, Region region, BranchStatus status,
        Instant modifiedTime, String modifiedBy, long version) {

    public static BranchResponse from(Branch b) {
        return new BranchResponse(b.getId(), b.getCode(), b.getName(), b.getRegion(), b.getStatus(),
                b.getModifiedTime(), b.getModifiedBy(), b.getVersion());
    }
}
