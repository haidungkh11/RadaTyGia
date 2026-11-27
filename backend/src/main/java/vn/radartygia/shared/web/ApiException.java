package vn.radartygia.shared.web;

import java.util.List;
import org.springframework.http.HttpStatus;

/**
 * Expected business error with a stable code and a client-safe message. The message is returned to the caller,
 * so it must never contain secrets, SQL, or internal details.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final List<FieldError> errors;

    /** Per-field / per-cell problem, e.g. field "duong_cong_gap!C4". Messages must be client-safe. */
    public record FieldError(String field, String message) {
    }

    public ApiException(HttpStatus status, String code, String safeMessage) {
        this(status, code, safeMessage, List.of());
    }

    public ApiException(HttpStatus status, String code, String safeMessage, List<FieldError> errors) {
        super(safeMessage);
        this.status = status;
        this.code = code;
        this.errors = List.copyOf(errors);
    }

    public List<FieldError> getErrors() {
        return errors;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
