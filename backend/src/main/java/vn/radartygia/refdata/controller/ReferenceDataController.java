package vn.radartygia.refdata.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.radartygia.refdata.dto.HolidayRequest;
import vn.radartygia.refdata.dto.HolidayResponse;
import vn.radartygia.refdata.service.ReferenceDataService;

@RestController
@RequestMapping("/api/v1/holidays")
@Validated
@Tag(name = "Reference data")
@SecurityRequirement(name = "bearerAuth")
public class ReferenceDataController {

    private final ReferenceDataService service;

    public ReferenceDataController(ReferenceDataService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('REFERENCE_DATA_MANAGE')")
    @Operation(summary = "Ngày nghỉ thị trường VN / US của một năm")
    public List<HolidayResponse> list(@RequestParam @Min(2000) @Max(2100) int year) {
        return service.holidays(year);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('REFERENCE_DATA_MANAGE')")
    @Operation(summary = "Thêm ngày nghỉ")
    public ResponseEntity<HolidayResponse> create(@Valid @RequestBody HolidayRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createHoliday(request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('REFERENCE_DATA_MANAGE')")
    @Operation(summary = "Xóa ngày nghỉ (có ghi nhật ký)")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deleteHoliday(id);
        return ResponseEntity.noContent().build();
    }
}
