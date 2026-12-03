package com.discordvoice.core.discord;

public record StoredToken(String accessToken, String refreshToken, long expiresAt) {

  private static final long EXPIRY_MARGIN_MILLIS = 60_000L;

  public boolean isExpired() {
    return System.currentTimeMillis() + EXPIRY_MARGIN_MILLIS >= this.expiresAt;
  }

  @Override
  public String toString() {
    return "StoredToken[accessToken=***, refreshToken=***, expiresAt=" + this.expiresAt + "]";
  }

  public boolean canRefresh() {
    return this.refreshToken != null && !this.refreshToken.isBlank();
  }
}
