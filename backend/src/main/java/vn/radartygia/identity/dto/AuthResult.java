package vn.radartygia.identity.dto;

/** Internal result of login/refresh: the response body plus the raw refresh token for the cookie. */
public record AuthResult(AuthResponse response, String refreshToken) {

    @Override
    public String toString() {
        return "AuthResult[user=" + response.user().username() + ", refreshToken=***]";
    }
}
