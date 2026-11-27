package vn.radartygia.branch.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.radartygia.branch.dto.BranchRequest;
import vn.radartygia.branch.dto.BranchResponse;
import vn.radartygia.branch.service.BranchService;

@RestController
@RequestMapping("/api/v1/branches")
@Tag(name = "Branches")
@SecurityRequirement(name = "bearerAuth")
public class BranchController {

    private final BranchService service;

    public BranchController(BranchService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('BRANCH_MANAGE') or hasAuthority('USER_VIEW')")
    @Operation(summary = "Danh mục chi nhánh (theo mã)")
    public List<BranchResponse> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('BRANCH_MANAGE') or hasAuthority('USER_VIEW')")
    @Operation(summary = "Chi tiết chi nhánh")
    public BranchResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('BRANCH_MANAGE')")
    @Operation(summary = "Thêm chi nhánh")
    public ResponseEntity<BranchResponse> create(@Valid @RequestBody BranchRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('BRANCH_MANAGE')")
    @Operation(summary = "Cập nhật chi nhánh (cần version hiện tại; ngừng hoạt động thay cho xóa)")
    public BranchResponse update(@PathVariable Long id, @Valid @RequestBody BranchRequest request) {
        return service.update(id, request);
    }
}
