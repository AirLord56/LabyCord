package com.discordvoice.core;

import com.discordvoice.core.discord.DiscordCredentials;
import com.discordvoice.core.discord.StoredToken;
import java.util.concurrent.atomic.AtomicBoolean;
import net.labymod.api.util.ThreadSafe;

public class ConfigCredentials implements DiscordCredentials {

  public static final String APPLICATION_ID =
      "1577616778111094917";

  private final DiscordVoice addon;
  private final AtomicBoolean authorizationAllowed;

  public ConfigCredentials(
      DiscordVoice addon,
      boolean authorizationAllowed
  ) {
    this.addon = addon;
    this.authorizationAllowed =
        new AtomicBoolean(authorizationAllowed);
  }

  @Override
  public String clientId() {
    return APPLICATION_ID;
  }

  @Override
  public boolean consumeAuthorizationPermission() {
    return this.addon.isCurrentCredentials(this)
        && this.authorizationAllowed.getAndSet(false);
  }

  @Override
  public StoredToken loadToken() {
    return this.addon.tokenStore().load();
  }

  @Override
  public void saveToken(StoredToken token) {
    this.authorizationAllowed.set(false);
    this.update(token);
  }

  @Override
  public void clearToken() {
    this.update(null);
  }

  private void update(StoredToken token) {
    ThreadSafe.executeOnRenderThread(() -> {
      if (!this.addon.isCurrentCredentials(this)) {
        return;
      }

      if (token == null) {
        this.addon.tokenStore().clear();
      } else {
        this.addon.tokenStore().save(token);
      }
    });
  }
}
