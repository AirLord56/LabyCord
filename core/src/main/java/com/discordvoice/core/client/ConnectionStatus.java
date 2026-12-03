package com.discordvoice.core.client;

import com.discordvoice.core.discord.DiscordException;
import com.discordvoice.core.discord.RpcTimeoutException;
import java.io.IOException;

public enum ConnectionStatus {
  DISCONNECTED("disconnected"),
  CONNECTING("connecting"),
  HANDSHAKING("handshaking"),
  AUTHENTICATING("authorizing"),
  SUBSCRIBING("subscribing"),
  CONNECTED("connected"),
  IPC_UNAVAILABLE("ipcUnavailable"),
  RETRYING("retrying"),
  AUTHORIZATION_REQUIRED("authorizationRequired"),
  AUTHORIZATION_TIMEOUT("authorizationTimeout"),
  AUTHORIZATION_REJECTED("authorizationRejected"),
  RPC_REJECTED("rpcRejected"),
  INVALID_APPLICATION("invalidApplication"),
  TIMED_OUT("timedOut");

  private final String key;

  ConnectionStatus(String key) {
    this.key = key;
  }

  public String key() {
    return this.key;
  }

  public static ConnectionStatus failure(ConnectionStatus phase, IOException exception) {
    if (exception instanceof DiscordException discord) {
      return switch (discord.getCode()) {
        case -4 -> AUTHORIZATION_REQUIRED;
        case -2 -> AUTHORIZATION_TIMEOUT;
        default -> phase == AUTHENTICATING ? AUTHORIZATION_REJECTED : RPC_REJECTED;
      };
    }
    if (exception instanceof RpcTimeoutException) {
      return TIMED_OUT;
    }
    return phase == CONNECTING ? IPC_UNAVAILABLE : RETRYING;
  }
}
