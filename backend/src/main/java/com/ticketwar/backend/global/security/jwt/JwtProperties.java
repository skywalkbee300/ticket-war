package com.ticketwar.backend.global.security.jwt;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Validated
@Component
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {

    @NotBlank
    private String secret;

    @Positive
    private long accessTokenExpirationSeconds;
    @Positive
    private long refreshTokenExpirationSeconds;
    @NotBlank
    private String refreshTokenCookieName;
    private boolean refreshTokenCookieSecure;
    @NotBlank
    private String refreshTokenCookieSameSite;

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getAccessTokenExpirationSeconds() {
        return accessTokenExpirationSeconds;
    }

    public void setAccessTokenExpirationSeconds(long accessTokenExpirationSeconds) {
        this.accessTokenExpirationSeconds = accessTokenExpirationSeconds;
    }

    public long getRefreshTokenExpirationSeconds() {
        return refreshTokenExpirationSeconds;
    }

    public void setRefreshTokenExpirationSeconds(long refreshTokenExpirationSeconds) {
        this.refreshTokenExpirationSeconds = refreshTokenExpirationSeconds;
    }

    public String getRefreshTokenCookieName() {
        return refreshTokenCookieName;
    }

    public void setRefreshTokenCookieName(String refreshTokenCookieName) {
        this.refreshTokenCookieName = refreshTokenCookieName;
    }

    public boolean isRefreshTokenCookieSecure() {
        return refreshTokenCookieSecure;
    }

    public void setRefreshTokenCookieSecure(boolean refreshTokenCookieSecure) {
        this.refreshTokenCookieSecure = refreshTokenCookieSecure;
    }

    public String getRefreshTokenCookieSameSite() {
        return refreshTokenCookieSameSite;
    }

    public void setRefreshTokenCookieSameSite(String refreshTokenCookieSameSite) {
        this.refreshTokenCookieSameSite = refreshTokenCookieSameSite;
    }
}
