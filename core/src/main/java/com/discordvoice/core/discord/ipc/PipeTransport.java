package com.discordvoice.core.discord.ipc;

import java.io.EOFException;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.RandomAccessFile;

/**
 * Windows named-pipe transport.
 */
public class PipeTransport implements IpcTransport {

  private static final long POLL_MILLIS = 15L;

  private final RandomAccessFile pipe;
  private final FileInputStream input;
  private volatile boolean closed;

  public PipeTransport(String path) throws IOException {
    this.pipe = new RandomAccessFile(path, "rw");
    this.input = new FileInputStream(this.pipe.getFD());
  }

  /**
   * Blocking pipe reads prevent concurrent writes on Windows; read only when data is available.
   */
  @Override
  public void readFully(byte[] buffer) throws IOException {
    int offset = 0;
    while (offset < buffer.length) {
      if (this.closed) {
        throw new EOFException("Conexión cerrada");
      }

      int available = this.input.available();
      if (available == 0) {
        this.pause();
        continue;
      }

      int read = this.input.read(buffer, offset, Math.min(available, buffer.length - offset));
      if (read < 0) {
        throw new EOFException("Discord cerró la conexión");
      }

      offset += read;
    }
  }

  @Override
  public void write(byte[] data) throws IOException {
    this.pipe.write(data);
  }

  @Override
  public void close() throws IOException {
    this.closed = true;
    this.pipe.close();
  }

  private void pause() throws InterruptedIOException {
    try {
      Thread.sleep(POLL_MILLIS);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new InterruptedIOException("Lectura interrumpida");
    }
  }
}
