package vn.radartygia.costprice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
import vn.radartygia.costprice.dto.BulkDeleteRequest;
import vn.radartygia.costprice.dto.CostPriceRequest;
import vn.radartygia.costprice.dto.CostPriceResponse;
import vn.radartygia.costprice.dto.CostPriceSearchCriteria;
import vn.radartygia.costprice.service.CostPriceService;
import vn.radartygia.shared.web.PageResponse;

@RestController
@RequestMapping("/api/v1/cost-prices")
@Validated
@Tag(name = "Cost prices")
@SecurityRequirement(name = "bearerAuth")
public class CostPriceController {

    private final CostPriceService service;

    public CostPriceController(CostPriceService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('COST_PRICE_VIEW')")
    @Operation(summary = "Danh sách giá vốn (mới nhất trước), lọc theo ngoại tệ và khoảng ngày dữ liệu")
    public PageResponse<CostPriceResponse> search(
            @RequestParam(required = false) @Pattern(regexp = "^[A-Za-z]{3}$") String baseCurrency,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Sort sort = Sort.by(Sort.Order.desc("dataDate"), Sort.Order.asc("baseCurrency"), Sort.Order.desc("id"));
        return service.search(new CostPriceSearchCriteria(baseCurrency, from, to), PageRequest.of(page, size, sort));
    }

    @GetMapping("/currencies")
    @PreAuthorize("hasAuthority('COST_PRICE_VIEW')")
    @Operation(summary = "Các ngoại tệ đã có giá vốn (A→Z), dùng cho ô chọn của biểu đồ")
    public List<String> currencies() {
        return service.currencies();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('COST_PRICE_VIEW')")
    @Operation(summary = "Chi tiết giá vốn")
    public CostPriceResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('COST_PRICE_MANAGE')")
    @Operation(summary = "Thêm giá vốn (mỗi ngoại tệ một bản ghi cho mỗi ngày dữ liệu)")
    public ResponseEntity<CostPriceResponse> create(@Valid @RequestBody CostPriceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('COST_PRICE_MANAGE')")
    @Operation(summary = "Cập nhật giá vốn (cần gửi version hiện tại)")
    public CostPriceResponse update(@PathVariable Long id, @Valid @RequestBody CostPriceRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('COST_PRICE_MANAGE')")
    @Operation(summary = "Xóa giá vốn (xóa hẳn, có ghi nhật ký)")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/bulk-delete")
    @PreAuthorize("hasAuthority('COST_PRICE_MANAGE')")
    @Operation(summary = "Xóa nhiều bản ghi đã chọn (tối đa 100)")
    public Map<String, Integer> deleteAll(@Valid @RequestBody BulkDeleteRequest request) {
        return Map.of("deleted", service.deleteAll(request.ids()));
    }
}
