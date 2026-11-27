package vn.radartygia.identity.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.radartygia.identity.dto.AuthResponse;
import vn.radartygia.identity.dto.AuthResult;
import vn.radartygia.identity.dto.LoginRequest;
import vn.radartygia.identity.security.JwtProperties;
import vn.radartygia.identity.service.AuthService;
import vn.radartygia.user.dto.RegisterRequest;
import vn.radartygia.user.dto.UserResponse;
import vn.radartygia.user.service.UserService;

@RestController
@RequestMapping(AuthController.BASE_PATH)
@Tag(name = "Auth")
public class AuthController {

    static final String BASE_PATH = "/api/v1/auth";

    private final AuthService authService;
    private final UserService userService;
    private final JwtProperties jwtProperties;

    public AuthController(AuthService authService, UserService userService, JwtProperties jwtProperties) {
        this.authService = authService;
        this.userService = userService;
        this.jwtProperties = jwtProperties;
    }

    @PostMapping("/register")
    @Operation(summary = "Đăng ký tài khoản mới (quyền KH)")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Đăng nhập; trả access token, refresh token đặt trong cookie HttpOnly")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return withRefreshCookie(authService.login(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Cấp lại access token từ refresh cookie (xoay vòng refresh token)")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = "${app.jwt.refresh-cookie-name:rtg_refresh}", required = false) String refreshToken) {
        return withRefreshCookie(authService.refresh(refreshToken));
    }

    @PostMapping("/logout")
    @Operation(summary = "Đăng xuất; thu hồi refresh token")
    public ResponseEntity<Void> logout(
            @CookieValue(name = "${app.jwt.refresh-cookie-name:rtg_refresh}", required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
                .build();
    }

    private ResponseEntity<AuthResponse> withRefreshCookie(AuthResult result) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(result.refreshToken(), jwtProperties.refreshTokenTtl()).toString())
                .body(result.response());
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(jwtProperties.refreshCookieName(), value)
                .httpOnly(true)
                .secure(jwtProperties.refreshCookieSecure())
                .sameSite("Strict")
                .path(BASE_PATH)
                .maxAge(maxAge)
                .build();
    }
}
