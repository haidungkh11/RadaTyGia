package vn.radartygia.customer.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.radartygia.customer.dto.CustomerRequest;
import vn.radartygia.customer.dto.CustomerResponse;
import vn.radartygia.customer.dto.CustomerSearchCriteria;
import vn.radartygia.customer.dto.ForecastNeedResponse;
import vn.radartygia.customer.dto.FxDealResponse;
import vn.radartygia.customer.dto.LoanRequest;
import vn.radartygia.customer.dto.LoanResponse;
import vn.radartygia.customer.dto.ObligationRequest;
import vn.radartygia.customer.dto.ObligationResponse;
import vn.radartygia.customer.dto.RmOption;
import vn.radartygia.customer.service.CustomerService;
import vn.radartygia.shared.web.PageResponse;

@RestController
@RequestMapping("/api/v1")
@Validated
@Tag(name = "Customers")
@SecurityRequirement(name = "bearerAuth")
public class CustomerController {

    private final CustomerService service;

    public CustomerController(CustomerService service) {
        this.service = service;
    }

    // ---------------------------------------------------------------- customers

    @GetMapping("/customers")
    @PreAuthorize("hasAuthority('CUSTOMER_VIEW')")
    @Operation(summary = "Danh sách khách hàng (theo chi nhánh của người dùng; TSC xem tất cả, lọc được theo chi nhánh)")
    public PageResponse<CustomerResponse> search(@RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(required = false) Long branchId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size, Authentication auth) {
        return service.search(new CustomerSearchCriteria(q, branchId),
                PageRequest.of(page, size, Sort.by("cif")), auth.getName());
    }

    @GetMapping("/customers/{id}")
    @PreAuthorize("hasAuthority('CUSTOMER_VIEW')")
    @Operation(summary = "Hồ sơ khách hàng")
    public CustomerResponse get(@PathVariable Long id, Authentication auth) {
        return service.get(id, auth.getName());
    }

    @GetMapping("/customers/rm-options")
    @PreAuthorize("hasAuthority('CUSTOMER_MANAGE')")
    @Operation(summary = "Cán bộ KDNT đang hoạt động của chi nhánh (chọn người phụ trách)")
    public List<RmOption> rmOptions(@RequestParam Long branchId, Authentication auth) {
        return service.rmOptions(branchId, auth.getName());
    }

    @PostMapping("/customers")
    @PreAuthorize("hasAuthority('CUSTOMER_MANAGE')")
    @Operation(summary = "Thêm khách hàng")
    public ResponseEntity<CustomerResponse> create(@Valid @RequestBody CustomerRequest request, Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request, auth.getName()));
    }

    @PutMapping("/customers/{id}")
    @PreAuthorize("hasAuthority('CUSTOMER_MANAGE')")
    @Operation(summary = "Cập nhật khách hàng (cần version hiện tại)")
    public CustomerResponse update(@PathVariable Long id, @Valid @RequestBody CustomerRequest request,
            Authentication auth) {
        return service.update(id, request, auth.getName());
    }

    @DeleteMapping("/customers/{id}")
    @PreAuthorize("hasAuthority('CUSTOMER_MANAGE')")
    @Operation(summary = "Xóa khách hàng cùng nghĩa vụ, khoản vay, dữ liệu đã nạp (có ghi nhật ký)")
    public ResponseEntity<Void> delete(@PathVariable Long id, Authentication auth) {
        service.delete(id, auth.getName());
        return ResponseEntity.noContent().build();
    }

    // ---------------------------------------------------------------- obligations

    @GetMapping("/customers/{id}/obligations")
    @PreAuthorize("hasAuthority('CUSTOMER_VIEW')")
    @Operation(summary = "Nghĩa vụ TTTM của khách (theo ngày thanh toán)")
    public List<ObligationResponse> obligations(@PathVariable Long id, Authentication auth) {
        return service.obligations(id, auth.getName());
    }

    @PostMapping("/customers/{id}/obligations")
    @PreAuthorize("hasAuthority('CUSTOMER_MANAGE')")
    @Operation(summary = "Thêm nghĩa vụ TTTM")
    public ResponseEntity<ObligationResponse> createObligation(@PathVariable Long id,
            @Valid @RequestBody ObligationRequest request, Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createObligation(id, request, auth.getName()));
    }

    @PutMapping("/obligations/{id}")
    @PreAuthorize("hasAuthority('CUSTOMER_MANAGE')")
    @Operation(summary = "Cập nhật nghĩa vụ TTTM (cần version hiện tại)")
    public ObligationResponse updateObligation(@PathVariable Long id, @Valid @RequestBody ObligationRequest request,
            Authentication auth) {
        return service.updateObligation(id, request, auth.getName());
    }

    @DeleteMapping("/obligations/{id}")
    @PreAuthorize("hasAuthority('CUSTOMER_MANAGE')")
    @Operation(summary = "Xóa nghĩa vụ TTTM (có ghi nhật ký)")
    public ResponseEntity<Void> deleteObligation(@PathVariable Long id, Authentication auth) {
        service.deleteObligation(id, auth.getName());
        return ResponseEntity.noContent().build();
    }

    // ---------------------------------------------------------------- loans

    @GetMapping("/customers/{id}/loans")
    @PreAuthorize("hasAuthority('CUSTOMER_VIEW')")
    @Operation(summary = "Khoản vay của khách")
    public List<LoanResponse> loans(@PathVariable Long id, Authentication auth) {
        return service.loans(id, auth.getName());
    }

    @PostMapping("/customers/{id}/loans")
    @PreAuthorize("hasAuthority('CUSTOMER_MANAGE')")
    @Operation(summary = "Thêm khoản vay")
    public ResponseEntity<LoanResponse> createLoan(@PathVariable Long id, @Valid @RequestBody LoanRequest request,
            Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createLoan(id, request, auth.getName()));
    }

    @PutMapping("/loans/{id}")
    @PreAuthorize("hasAuthority('CUSTOMER_MANAGE')")
    @Operation(summary = "Cập nhật khoản vay (cần version hiện tại)")
    public LoanResponse updateLoan(@PathVariable Long id, @Valid @RequestBody LoanRequest request,
            Authentication auth) {
        return service.updateLoan(id, request, auth.getName());
    }

    @DeleteMapping("/loans/{id}")
    @PreAuthorize("hasAuthority('CUSTOMER_MANAGE')")
    @Operation(summary = "Xóa khoản vay (có ghi nhật ký)")
    public ResponseEntity<Void> deleteLoan(@PathVariable Long id, Authentication auth) {
        service.deleteLoan(id, auth.getName());
        return ResponseEntity.noContent().build();
    }

    // ---------------------------------------------------------------- imported tables

    @GetMapping("/customers/{id}/forecast-needs")
    @PreAuthorize("hasAuthority('CUSTOMER_VIEW')")
    @Operation(summary = "Nhu cầu dự kiến của khách (nạp từ Excel)")
    public List<ForecastNeedResponse> forecastNeeds(@PathVariable Long id, Authentication auth) {
        return service.forecastNeeds(id, auth.getName());
    }

    @GetMapping("/customers/{id}/deals")
    @PreAuthorize("hasAuthority('CUSTOMER_VIEW')")
    @Operation(summary = "Giao dịch đã chốt của khách (nạp từ Excel)")
    public List<FxDealResponse> deals(@PathVariable Long id, Authentication auth) {
        return service.deals(id, auth.getName());
    }
}
