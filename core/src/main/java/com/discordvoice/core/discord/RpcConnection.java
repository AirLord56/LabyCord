package com.discordvoice.core.discord;

import com.discordvoice.core.discord.ipc.IpcTransport;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Discord RPC framing and request correlation. Responses are matched by nonce; unsolicited
 * frames are dispatched as events.
 */
public class RpcConnection implements Closeable {

  private static final int OP_HANDSHAKE = 0;
  private static final int OP_FRAME = 1;
  private static final int OP_CLOSE = 2;
  private static final int OP_PING = 3;
  private static final int OP_PONG = 4;

  private static final int HEADER_SIZE = 8;
  private static final int MAX_PAYLOAD_SIZE = 16 * 1024 * 1024;
  private static final int PROTOCOL_VERSION = 1;
  private static final int FIRST_ERROR_CLOSE_CODE = 4000;

  private static final long READY_TIMEOUT_SECONDS = 10L;
  private static final long REQUEST_TIMEOUT_SECONDS = 15L;

  private final IpcTransport transport;
  private final DiscordLogger logger;
  private final RpcEventListener listener;

  private final Map<String, CompletableFuture<JsonElement>> pending = new ConcurrentHashMap<>();
  private final CompletableFuture<JsonObject> ready = new CompletableFuture<>();
  private final CountDownLatch closedLatch = new CountDownLatch(1);
  private final Object writeLock = new Object();

  private volatile boolean closed;

  public RpcConnection(IpcTransport transport, DiscordLogger logger, RpcEventListener listener) {
    this.transport = transport;
    this.logger = logger;
    this.listener = listener;
  }

  public void start() {
    Thread reader = new Thread(this::readLoop, "Discord-Reader");
    reader.setDaemon(true);
    reader.start();
  }

  public JsonObject handshake(String clientId) throws IOException, InterruptedException {
    JsonObject payload = new JsonObject();
    payload.addProperty("v", PROTOCOL_VERSION);
    payload.addProperty("client_id", clientId);
    this.writePacket(OP_HANDSHAKE, payload.toString());
    return this.await(this.ready, READY_TIMEOUT_SECONDS);
  }

  public JsonElement request(String command, JsonObject args)
      throws IOException, InterruptedException {
    return this.request(command, null, args, REQUEST_TIMEOUT_SECONDS);
  }

  public JsonElement request(String command, String event, JsonObject args, long timeoutSeconds)
      throws IOException, InterruptedException {
    String nonce = UUID.randomUUID().toString();
    JsonObject frame = new JsonObject();
    frame.addProperty("cmd", command);
    frame.addProperty("nonce", nonce);
    if (event != null) {
      frame.addProperty("evt", event);
    }

    frame.add("args", args == null ? new JsonObject() : args);

    CompletableFuture<JsonElement> future = new CompletableFuture<>();
    this.pending.put(nonce, future);
    try {
      this.writePacket(OP_FRAME, frame.toString());
      return this.await(future, timeoutSeconds);
    } finally {
      this.pending.remove(nonce);
    }
  }

  public void subscribe(String event, JsonObject args) throws IOException, InterruptedException {
    this.request("SUBSCRIBE", event, args, REQUEST_TIMEOUT_SECONDS);
  }

  public void unsubscribe(String event, JsonObject args) throws IOException, InterruptedException {
    this.request("UNSUBSCRIBE", event, args, REQUEST_TIMEOUT_SECONDS);
  }

  public void awaitClosed() throws InterruptedException {
    this.closedLatch.await();
  }

  @Override
  public void close() {
    this.closed = true;
    try {
      this.transport.close();
    } catch (IOException exception) {
      // The transport may already be closed.
    }
  }

  private void readLoop() {
    try {
      while (!this.closed) {
        this.readPacket();
      }
    } catch (IOException exception) {
      if (!this.closed) {
        this.logger.debug("Discord IPC reader closed (" + exception.getClass().getSimpleName() + ").");
      }
    } catch (RuntimeException exception) {
      this.logger.error("Discord IPC reader failed.", exception);
    } finally {
      this.shutdown(new IOException("Conexión con Discord cerrada"));
    }
  }

  private void readPacket() throws IOException {
    byte[] header = new byte[HEADER_SIZE];
    this.transport.readFully(header);

    ByteBuffer buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
    int opcode = buffer.getInt();
    int length = buffer.getInt();
    if (length < 0 || length > MAX_PAYLOAD_SIZE) {
      throw new IOException("Tamaño de paquete no válido: " + length);
    }

    byte[] body = new byte[length];
    this.transport.readFully(body);
    String payload = new String(body, StandardCharsets.UTF_8);
    this.logger.debug("[Discord <<] opcode=" + opcode + ", bytes=" + length);

    switch (opcode) {
      case OP_FRAME -> this.handleFrameSafely(payload);
      case OP_PING -> this.writePacket(OP_PONG, payload);
      case OP_CLOSE -> this.handleClose(payload);
      default -> this.logger.debug("Ignored packet, opcode " + opcode);
    }
  }

  private void handleFrameSafely(String payload) {
    try {
      this.handleFrame(payload);
    } catch (RuntimeException exception) {
      this.logger.warn("Ignored malformed Discord message.");
    }
  }

  private void handleFrame(String payload) {
    JsonObject frame = JsonParser.parseString(payload).getAsJsonObject();
    String event = Json.string(frame, "evt");
    String nonce = Json.string(frame, "nonce");
    JsonElement data = frame.get("data");

    if ("READY".equals(event)) {
      if (data != null && data.isJsonObject()) {
        this.ready.complete(data.getAsJsonObject());
      }

      return;
    }

    CompletableFuture<JsonElement> future = nonce == null ? null : this.pending.get(nonce);
    if (future != null) {
      if ("ERROR".equals(event)) {
        future.completeExceptionally(this.toException(data));
      } else {
        future.complete(data == null ? JsonNull.INSTANCE : data);
      }

      return;
    }

    if ("ERROR".equals(event)) {
      this.logger.warn("Discord returned an error (code " + this.toException(data).getCode() + ").");
      return;
    }

    if (event != null && data != null && data.isJsonObject()) {
      this.listener.onEvent(event, data.getAsJsonObject());
    }
  }

  private void handleClose(String payload) {
    int code = -1;
    String message = null;
    try {
      JsonObject frame = JsonParser.parseString(payload).getAsJsonObject();
      JsonElement codeElement = frame.get("code");
      code = codeElement == null ? -1 : codeElement.getAsInt();
      message = Json.string(frame, "message");
    } catch (RuntimeException exception) {
      this.logger.debug("Malformed Discord close packet.");
    }

    IOException reason;
    if (code >= FIRST_ERROR_CLOSE_CODE) {
      reason = new DiscordException(code, message);
    } else {
      reason = new IOException("Discord cerró la conexión (" + code + ")");
    }

    this.ready.completeExceptionally(reason);
    this.failPending(reason);
    this.closed = true;
  }

  private DiscordException toException(JsonElement data) {
    if (data == null || !data.isJsonObject()) {
      return new DiscordException(-1, "Error desconocido");
    }

    JsonObject error = data.getAsJsonObject();
    JsonElement code = error.get("code");
    int value = code != null && code.isJsonPrimitive() ? code.getAsInt() : -1;
    return new DiscordException(value, Json.string(error, "message"));
  }

  private void writePacket(int opcode, String payload) throws IOException {
    if (this.closed) {
      throw new IOException("Conexión con Discord cerrada");
    }

    byte[] body = payload.getBytes(StandardCharsets.UTF_8);
    this.logger.debug("[Discord >>] opcode=" + opcode + ", bytes=" + body.length);
    ByteBuffer buffer = ByteBuffer.allocate(HEADER_SIZE + body.length)
        .order(ByteOrder.LITTLE_ENDIAN);
    buffer.putInt(opcode);
    buffer.putInt(body.length);
    buffer.put(body);

    synchronized (this.writeLock) {
      this.transport.write(buffer.array());
    }
  }

  private <T> T await(CompletableFuture<T> future, long timeoutSeconds)
      throws IOException, InterruptedException {
    try {
      return future.get(timeoutSeconds, TimeUnit.SECONDS);
    } catch (ExecutionException exception) {
      if (exception.getCause() instanceof IOException ioException) {
        throw ioException;
      }

      throw new IOException(exception.getCause());
    } catch (TimeoutException exception) {
      throw new RpcTimeoutException("Discord no respondió a tiempo");
    }
  }

  private void shutdown(IOException reason) {
    this.close();
    this.ready.completeExceptionally(reason);
    this.failPending(reason);
    this.closedLatch.countDown();
  }

  private void failPending(IOException reason) {
    for (CompletableFuture<JsonElement> future : this.pending.values()) {
      future.completeExceptionally(reason);
    }
  }
}
