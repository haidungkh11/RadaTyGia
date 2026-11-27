package vn.radartygia.identity.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.radartygia.identity.dto.AuthResponse;
import vn.radartygia.identity.dto.AuthResult;
import vn.radartygia.identity.dto.LoginRequest;
import vn.radartygia.identity.entity.RefreshToken;
import vn.radartygia.identity.repository.RefreshTokenRepository;
import vn.radartygia.identity.security.JwtProperties;
import vn.radartygia.identity.security.JwtTokenService;
import vn.radartygia.identity.service.AuthService;
import vn.radartygia.shared.web.ApiException;
import vn.radartygia.permission.service.PermissionService;
import vn.radartygia.user.dto.CurrentUserResponse;
import vn.radartygia.user.entity.User;
import vn.radartygia.user.repository.UserRepository;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtTokenService tokenService;
    private final JwtProperties jwtProperties;
    private final PermissionService permissionService;
    private final Clock clock;

    public AuthServiceImpl(AuthenticationManager authenticationManager, UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository, JwtTokenService tokenService,
            JwtProperties jwtProperties, PermissionService permissionService, Clock clock) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.tokenService = tokenService;
        this.jwtProperties = jwtProperties;
        this.permissionService = permissionService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public AuthResult login(LoginRequest request) {
        String username = request.username().strip().toLowerCase(Locale.ROOT);
        // Throws BadCredentialsException / DisabledException; mapped to a generic 401 by GlobalExceptionHandler.
        authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(username, request.password()));
        User user = userRepository.findByUsername(username).orElseThrow(AuthServiceImpl::invalidSession);
        log.info("Login succeeded: userId={}", user.getId());
        return issue(user);
    }

    @Override
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw invalidSession();
        }
        Instant now = clock.instant();
        RefreshToken token = refreshTokenRepository.findByTokenHash(JwtTokenService.hash(rawRefreshToken))
                .orElseThrow(AuthServiceImpl::invalidSession);
        User user = token.getUser();
        if (token.isRevoked()) {
            // A rotated token was presented again: possible theft. Revoke the whole family for this user.
            refreshTokenRepository.revokeAllForUser(user.getId(), now);
            log.warn("Refresh token reuse detected: userId={}", user.getId());
            throw invalidSession();
        }
        if (!token.isUsable(now) || !user.isActive()) {
            throw invalidSession();
        }
        token.revoke(now);
        return issue(user);
    }

    @Override
    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(JwtTokenService.hash(rawRefreshToken))
                .ifPresent(t -> t.revoke(clock.instant()));
    }

    private AuthResult issue(User user) {
        Instant now = clock.instant();
        String rawRefresh = tokenService.newRefreshToken();
        refreshTokenRepository.save(new RefreshToken(user, JwtTokenService.hash(rawRefresh), now,
                now.plus(jwtProperties.refreshTokenTtl())));
        AuthResponse body = new AuthResponse(tokenService.issueAccessToken(user), "Bearer",
                jwtProperties.accessTokenTtl().toSeconds(),
                CurrentUserResponse.from(user, permissionService.permissionsOf(user.getRole())));
        return new AuthResult(body, rawRefresh);
    }

    private static ApiException invalidSession() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN",
                "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.");
    }
}
