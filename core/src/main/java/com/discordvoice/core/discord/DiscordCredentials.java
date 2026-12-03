package com.discordvoice.core.discord;

public interface DiscordCredentials {

  String clientId();

  boolean consumeAuthorizationPermission();

  StoredToken loadToken();

  void saveToken(StoredToken token);

  void clearToken();
}
