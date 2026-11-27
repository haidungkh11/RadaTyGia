package vn.radartygia.identity.service;

import vn.radartygia.identity.dto.AuthResult;
import vn.radartygia.identity.dto.LoginRequest;

public interface AuthService {

    /** Verifies credentials and issues an access token plus a new refresh token. */
    AuthResult login(LoginRequest request);

    /** Rotates a refresh token: the old one is revoked and a new pair is issued. Reuse of a revoked token revokes all. */
    AuthResult refresh(String rawRefreshToken);

    /** Revokes the given refresh token if it exists. Idempotent. */
    void logout(String rawRefreshToken);
}
