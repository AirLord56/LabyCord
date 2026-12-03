package com.discordvoice.core.discord.ipc;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Locates the desktop Discord IPC endpoint. Local filesystem checks are required on Unix
 * to locate the socket; on Windows, the named pipe is opened directly.
 */
public final class IpcTransports {

  private static final int MAX_INDEX = 10;
  private static final String PIPE_PREFIX = "\\\\?\\pipe\\discord-ipc-";
  private static final String SOCKET_NAME = "discord-ipc-";
  private static final List<String> BASE_VARIABLES = List.of(
      "XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"
  );

  private IpcTransports() {
  }

  public static IpcTransport open() throws IOException {
    if (isWindows()) {
      return openPipe();
    }

    return openSocket();
  }

  private static boolean isWindows() {
    return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
  }

  private static IpcTransport openPipe() throws IOException {
    IOException lastError = null;
    for (int index = 0; index < MAX_INDEX; index++) {
      try {
        return new PipeTransport(PIPE_PREFIX + index);
      } catch (FileNotFoundException exception) {
        // The pipe is absent; continue probing.
      } catch (IOException exception) {
        lastError = exception;
      }
    }

    throw notFound(lastError);
  }

  private static IpcTransport openSocket() throws IOException {
    IOException lastError = null;
    Set<Path> directories = socketDirectories();
    for (int index = 0; index < MAX_INDEX; index++) {
      for (Path directory : directories) {
        Path socket = directory.resolve(SOCKET_NAME + index);
        if (!Files.exists(socket)) {
          continue;
        }

        try {
          return new SocketTransport(socket);
        } catch (IOException exception) {
          lastError = exception;
        }
      }
    }

    throw notFound(lastError);
  }

  private static IOException notFound(IOException lastError) {
    if (lastError == null) {
      return new IOException("No se encontró Discord, ¿está abierto?");
    }

    return new IOException("No se pudo abrir el canal de Discord (" + lastError.getMessage() + ")");
  }

  private static Set<Path> socketDirectories() {
    Set<Path> bases = new LinkedHashSet<>();
    for (String variable : BASE_VARIABLES) {
      String value = System.getenv(variable);
      if (value != null && !value.isBlank()) {
        bases.add(Path.of(value));
      }
    }

    bases.add(Path.of("/tmp"));

    Set<Path> directories = new LinkedHashSet<>();
    for (Path base : bases) {
      directories.add(base);
      directories.add(base.resolve("app/com.discordapp.Discord"));
      directories.add(base.resolve("snap.discord"));
    }

    return directories;
  }
}
