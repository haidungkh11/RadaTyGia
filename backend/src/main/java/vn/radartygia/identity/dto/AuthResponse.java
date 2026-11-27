package vn.radartygia.identity.dto;

import vn.radartygia.user.dto.CurrentUserResponse;

/** Returned on login/refresh. The refresh token is never in the body; it is set as an HttpOnly cookie. */
public record AuthResponse(String accessToken, String tokenType, long expiresIn, CurrentUserResponse user) {
}
