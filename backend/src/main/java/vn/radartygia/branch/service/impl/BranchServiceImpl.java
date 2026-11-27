package vn.radartygia.branch.service.impl;

import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.radartygia.audit.entity.AuditAction;
import vn.radartygia.audit.service.AuditService;
import vn.radartygia.branch.dto.BranchRequest;
import vn.radartygia.branch.dto.BranchResponse;
import vn.radartygia.branch.entity.Branch;
import vn.radartygia.branch.repository.BranchRepository;
import vn.radartygia.branch.service.BranchService;
import vn.radartygia.shared.web.ApiException;

@Service
public class BranchServiceImpl implements BranchService {

    private static final String TARGET = "BRANCH";

    private final BranchRepository repository;
    private final AuditService auditService;

    public BranchServiceImpl(BranchRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BranchResponse> list() {
        return repository.findAllByOrderByCodeAsc().stream().map(BranchResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BranchResponse get(Long id) {
        return BranchResponse.from(load(id));
    }

    @Override
    @Transactional
    public BranchResponse create(BranchRequest request) {
        String code = normalize(request.code());
        if (repository.existsByCode(code)) {
            throw duplicate(code);
        }
        Branch saved = repository.saveAndFlush(
                new Branch(code, request.name().strip(), request.region(), request.status()));
        auditService.record(AuditAction.BRANCH_CREATED, TARGET, String.valueOf(saved.getId()), code, saved.summary());
        return BranchResponse.from(saved);
    }

    @Override
    @Transactional
    public BranchResponse update(Long id, BranchRequest request) {
        Branch entity = load(id);
        if (request.version() == null || request.version() != entity.getVersion()) {
            throw new ApiException(HttpStatus.CONFLICT, "BRANCH_STALE",
                    "Chi nhánh đã được người khác cập nhật. Vui lòng tải lại rồi thử lại.");
        }
        String code = normalize(request.code());
        if (repository.existsByCodeAndIdNot(code, id)) {
            throw duplicate(code);
        }
        String before = entity.summary();
        entity.update(code, request.name().strip(), request.region(), request.status());
        repository.flush();
        auditService.record(AuditAction.BRANCH_UPDATED, TARGET, String.valueOf(id), code,
                before + " → " + entity.summary());
        return BranchResponse.from(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<Branch> findByCode(String code) {
        return repository.findByCode(normalize(code));
    }

    @Override
    @Transactional(readOnly = true)
    public Branch requireActive(Long id) {
        Branch branch = load(id);
        if (!branch.isActive()) {
            throw new ApiException(HttpStatus.CONFLICT, "BRANCH_INACTIVE",
                    "Chi nhánh " + branch.getCode() + " đã ngừng hoạt động.");
        }
        return branch;
    }

    private Branch load(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "BRANCH_NOT_FOUND", "Không tìm thấy chi nhánh."));
    }

    private static String normalize(String code) {
        return code.strip().toUpperCase(Locale.ROOT);
    }

    private static ApiException duplicate(String code) {
        return new ApiException(HttpStatus.CONFLICT, "BRANCH_DUPLICATE", "Mã chi nhánh " + code + " đã tồn tại.");
    }
}
