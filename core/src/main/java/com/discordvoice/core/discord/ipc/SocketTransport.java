package com.discordvoice.core.discord.ipc;

import java.io.EOFException;
import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.nio.file.Path;

/**
 * Unix domain socket transport for Linux and macOS.
 */
public class SocketTransport implements IpcTransport {

  private final SocketChannel channel;

  public SocketTransport(Path socketPath) throws IOException {
    this.channel = SocketChannel.open(StandardProtocolFamily.UNIX);
    try {
      this.channel.connect(UnixDomainSocketAddress.of(socketPath));
    } catch (IOException exception) {
      this.channel.close();
      throw exception;
    }
  }

  @Override
  public void readFully(byte[] buffer) throws IOException {
    ByteBuffer target = ByteBuffer.wrap(buffer);
    while (target.hasRemaining()) {
      if (this.channel.read(target) < 0) {
        throw new EOFException("Discord cerró la conexión");
      }
    }
  }

  @Override
  public void write(byte[] data) throws IOException {
    ByteBuffer source = ByteBuffer.wrap(data);
    while (source.hasRemaining()) {
      this.channel.write(source);
    }
  }

  @Override
  public void close() throws IOException {
    this.channel.close();
  }
}
