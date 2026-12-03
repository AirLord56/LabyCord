package com.discordvoice.core.discord.ipc;

import java.io.Closeable;
import java.io.IOException;

/**
 * Bidirectional byte transport to the Discord desktop client.
 */
public interface IpcTransport extends Closeable {

  /**
   * Blocks until the entire buffer has been filled.
   */
  void readFully(byte[] buffer) throws IOException;

  void write(byte[] data) throws IOException;
}
