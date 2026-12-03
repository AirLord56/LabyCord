package com.discordvoice.core;

import com.discordvoice.core.discord.StoredToken;
import com.discordvoice.core.discord.WindowsTokenCipher;

/**
 * Owns local authorization tokens. Configuration writes occur on the client thread;
 * the Discord connection reads the volatile in-memory copy.
 */
final class LocalTokenStore {

  private final DiscordVoice addon;
  private volatile StoredToken current;
  private boolean warned;

  LocalTokenStore(DiscordVoice addon) {
    this.addon = addon;
  }

  void initialize() {
    DiscordVoiceConfiguration config = this.addon.configuration();
    String encrypted = config.encryptedToken().get();
    String access = config.accessToken().get();
    String refresh = config.refreshToken().get();
    String clientId = config.tokenClientId().get();
    long expiresAt = config.tokenExpiresAt().get();
    boolean legacy = !empty(access) || !empty(refresh) || !empty(clientId)
        || expiresAt != 0L;

    this.current = null;
    if (!empty(encrypted)) {
      try {
        this.current = WindowsTokenCipher.unprotect(
            ConfigCredentials.APPLICATION_ID, encrypted);
      } catch (RuntimeException | LinkageError failure) {
        // Do not log exception details that may contain sensitive data.
        new AddonLogger(this.addon).warn(
            "Encrypted Discord authorization could not be restored. Reconnect Discord.");
        this.persist("");
        return;
      }
      if (legacy) {
        this.persist(encrypted);
      }
      return;
    }

    if (!empty(access) && ConfigCredentials.APPLICATION_ID.equals(clientId)) {
      // Migrate legacy authorization independently of the enabled setting.
      this.save(new StoredToken(access, refresh, expiresAt));
    } else if (legacy) {
      // Reject incomplete credentials or credentials for another application.
      this.persist("");
    }
  }

  StoredToken load() {
    return this.current;
  }

  void save(StoredToken token) {
    if (token == null || empty(token.accessToken())) {
      this.clear();
      return;
    }
    this.current = token;
    String encrypted = "";
    try {
      encrypted = WindowsTokenCipher.protect(ConfigCredentials.APPLICATION_ID, token);
    } catch (RuntimeException | LinkageError failure) {
      // Keep authorization in memory when encrypted storage is unavailable.
      if (!this.warned) {
        this.warned = true;
        new AddonLogger(this.addon).warn(
            "Encrypted storage unavailable; authorization is retained in memory only. "
                + "Authorize Discord again after restarting Minecraft.");
      }
    }
    this.persist(encrypted);
  }

  void clear() {
    this.current = null;
    this.persist("");
  }

  private void persist(String encrypted) {
    DiscordVoiceConfiguration config = this.addon.configuration();
    // Clear all legacy plaintext fields before saving the configuration.
    config.accessToken().set("");
    config.refreshToken().set("");
    config.tokenClientId().set("");
    config.tokenExpiresAt().set(0L);
    config.encryptedToken().set(encrypted);
    this.addon.saveConfiguration();
  }

  private static boolean empty(String value) {
    return value == null || value.isBlank();
  }
}
