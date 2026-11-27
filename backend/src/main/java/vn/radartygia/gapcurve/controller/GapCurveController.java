package vn.radartygia.gapcurve.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.radartygia.gapcurve.dto.CreateGapCurveRequest;
import vn.radartygia.gapcurve.dto.CurrentGapCurveResponse;
import vn.radartygia.gapcurve.dto.GapCurveDetail;
import vn.radartygia.gapcurve.dto.GapCurveDraft;
import vn.radartygia.gapcurve.dto.GapCurveSeries;
import vn.radartygia.gapcurve.dto.GapCurveSummary;
import vn.radartygia.gapcurve.dto.SpotSuggestion;
import vn.radartygia.gapcurve.service.GapCurveFileService;
import vn.radartygia.gapcurve.service.GapCurveService;
import vn.radartygia.shared.web.ApiException;
import vn.radartygia.shared.web.PageResponse;

@RestController
@RequestMapping("/api/v1/gap-curves")
@Validated
@Tag(name = "Gap curve")
@SecurityRequirement(name = "bearerAuth")
public class GapCurveController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final GapCurveService service;
    private final GapCurveFileService fileService;

    public GapCurveController(GapCurveService service, GapCurveFileService fileService) {
        this.service = service;
        this.fileService = fileService;
    }

    @GetMapping("/current")
    @PreAuthorize("hasAuthority('GAP_CURVE_VIEW')")
    @Operation(summary = "Bảng gap đang hiệu lực kèm Δ so với phiên trước (current = null nếu chưa có)")
    public CurrentGapCurveResponse current() {
        return new CurrentGapCurveResponse(service.current().orElse(null));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('GAP_CURVE_VIEW')")
    @Operation(summary = "Lịch sử các phiên (mới nhất trước)")
    public PageResponse<GapCurveSummary> history(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.history(PageRequest.of(page, size));
    }

    @GetMapping("/series")
    @PreAuthorize("hasAuthority('GAP_CURVE_VIEW')")
    @Operation(summary = "Chuỗi gap theo ngày của một kỳ hạn (phiên cuối mỗi ngày, Δ so với ngày trước), tối đa 366 ngày")
    public GapCurveSeries series(
            @RequestParam String tenor,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.series(tenor, from, to);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('GAP_CURVE_VIEW')")
    @Operation(summary = "Chi tiết một phiên kèm Δ so với phiên trước nó")
    public GapCurveDetail get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('GAP_CURVE_MANAGE')")
    @Operation(summary = "Cập nhật: lưu bảng nháp thành phiên mới đang hiệu lực")
    public ResponseEntity<GapCurveDetail> create(@Valid @RequestBody CreateGapCurveRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PostMapping(path = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('GAP_CURVE_MANAGE')")
    @Operation(summary = "Nạp file .xlsx/.csv vào bảng nháp (không lưu)")
    public GapCurveDraft importFile(@RequestPart("file") MultipartFile file) {
        return fileService.parse(file);
    }

    @GetMapping("/template")
    @PreAuthorize("hasAuthority('GAP_CURVE_VIEW')")
    @Operation(summary = "Tải file mẫu .xlsx (điền sẵn bảng đang hiệu lực)")
    public ResponseEntity<byte[]> template() {
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("mau_duong_cong_gap.xlsx").build().toString())
                .body(fileService.template());
    }

    @GetMapping("/spot-suggestion")
    @PreAuthorize("hasAuthority('GAP_CURVE_MANAGE') and hasAuthority('COST_PRICE_VIEW')")
    @Operation(summary = "Gợi ý spot mua/bán từ bảng giá vốn USD/VND của ngày dữ liệu")
    public SpotSuggestion spotSuggestion(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.spotSuggestion(date).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                "SPOT_NOT_FOUND", "Chưa có giá vốn USD/VND cho ngày này."));
    }
}
