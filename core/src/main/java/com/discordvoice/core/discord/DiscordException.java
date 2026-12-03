package com.discordvoice.core.discord;

import java.io.IOException;

/**
 * Discord RPC error response or error close code.
 */
public class DiscordException extends IOException {

  private static final long serialVersionUID = 1L;

  private final int code;

  public DiscordException(int code, String message) {
    super(message);
    this.code = code;
  }

  public int getCode() {
    return this.code;
  }
}
