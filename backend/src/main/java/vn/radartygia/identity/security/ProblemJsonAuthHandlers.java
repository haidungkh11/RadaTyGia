package vn.radartygia.identity.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import vn.radartygia.shared.web.CorrelationIdFilter;
import vn.radartygia.shared.web.ErrorCodes;

/**
 * Writes Problem Details for authentication/authorization failures raised in the security filter chain
 * (before MVC, so {@code GlobalExceptionHandler} is not involved). Messages are fixed strings.
 */
final class ProblemJsonAuthHandlers {

    private ProblemJsonAuthHandlers() {
    }

    static AuthenticationEntryPoint entryPoint() {
        return (request, response, ex) -> write(request, response, 401, "Unauthorized", ErrorCodes.UNAUTHORIZED,
                "Bạn cần đăng nhập để truy cập tài nguyên này.");
    }

    static AccessDeniedHandler accessDeniedHandler() {
        return (request, response, ex) -> write(request, response, 403, "Forbidden", ErrorCodes.FORBIDDEN,
                "Bạn không có quyền truy cập tài nguyên này.");
    }

    private static void write(HttpServletRequest request, HttpServletResponse response, int status, String title,
            String code, String detail) throws IOException {
        // Correlation IDs are validated to [A-Za-z0-9-] by CorrelationIdFilter, so no JSON escaping is needed.
        Object cid = request.getAttribute(CorrelationIdFilter.REQUEST_ATTRIBUTE);
        String body = "{\"type\":\"about:blank\",\"title\":\"" + title + "\",\"status\":" + status
                + ",\"detail\":\"" + detail + "\",\"code\":\"" + code + "\""
                + (cid != null ? ",\"correlationId\":\"" + cid + "\"" : "") + "}";
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(body);
    }
}
