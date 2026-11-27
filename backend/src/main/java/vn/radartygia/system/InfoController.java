package vn.radartygia.system;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/info")
@Tag(name = "System")
public class InfoController {

    /** Public application info. */
    public record InfoResponse(String name) {
    }

    private final InfoResponse info;

    public InfoController(@Value("${app.info.name}") String name) {
        this.info = new InfoResponse(name);
    }

    @GetMapping
    @Operation(summary = "Thông tin dự án (API mẫu, public)")
    public InfoResponse info() {
        return info;
    }
}
