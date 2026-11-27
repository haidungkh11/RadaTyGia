package vn.radartygia.branch.service;

import java.util.List;
import vn.radartygia.branch.dto.BranchRequest;
import vn.radartygia.branch.dto.BranchResponse;
import vn.radartygia.branch.entity.Branch;

public interface BranchService {

    /** All branches ordered by code (the catalogue is small). */
    List<BranchResponse> list();

    BranchResponse get(Long id);

    /** Duplicate code → 409 BRANCH_DUPLICATE. */
    BranchResponse create(BranchRequest request);

    /** Requires the current version (409 BRANCH_STALE). Branches are deactivated, never deleted. */
    BranchResponse update(Long id, BranchRequest request);

    /** Branch by code (case-insensitive), any status. */
    java.util.Optional<Branch> findByCode(String code);

    /** Loads an active branch for a new assignment; unknown → 404 BRANCH_NOT_FOUND, inactive → 409 BRANCH_INACTIVE. */
    Branch requireActive(Long id);
}
