package com.discordvoice.core.discord;

import java.io.IOException;

/**
 * A Discord RPC request exceeded its response timeout.
 */
public class RpcTimeoutException extends IOException {

  public RpcTimeoutException(String message) {
    super(message);
  }
}
