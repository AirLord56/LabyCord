package com.discordvoice.core.client;

import com.discordvoice.core.discord.DiscordAuthenticator;
import com.discordvoice.core.discord.DiscordCredentials;
import com.discordvoice.core.discord.DiscordException;
import com.discordvoice.core.discord.DiscordLogger;
import com.discordvoice.core.discord.Json;
import com.discordvoice.core.discord.RpcConnection;
import com.discordvoice.core.discord.ipc.IpcTransports;
import com.discordvoice.core.voice.VoiceControls;
import com.discordvoice.core.voice.VoiceTracker;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Manages a Discord IPC session and reconnection. Each instance has a single lifecycle.
 */
public class DiscordClient {

  private static final long RECONNECT_SECONDS = 10L;
  private static final long MAX_RETRY_SECONDS = 60L;

  private final DiscordCredentials credentials;
  private final DiscordLogger logger;
  private final DiscordAuthenticator authenticator;
  private final VoiceTracker tracker;
  private final ExecutorService events;
  private final ExecutorService commands;

  private volatile boolean running;
  private volatile boolean connected;
  private volatile ConnectionStatus status = ConnectionStatus.DISCONNECTED;
  private volatile RpcConnection connection;
  private volatile VoiceControls controls;

  private Thread worker;

  public DiscordClient(
      DiscordCredentials credentials,
      DiscordLogger logger
  ) {
    this(credentials, logger, DiscordAuthenticator.DEFAULT_TOKEN_URL);
  }

  public DiscordClient(
      DiscordCredentials credentials,
      DiscordLogger logger,
      String tokenUrl
  ) {
    this.credentials = credentials;
    this.logger = logger;

    this.authenticator =
        new DiscordAuthenticator(credentials, logger, tokenUrl);

    this.tracker = new VoiceTracker(logger);
    this.events = newExecutor("Discord-Events");
    this.commands = newExecutor("Discord-Commands");
  }

  private static ExecutorService newExecutor(String name) {
    return Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, name);
      thread.setDaemon(true);
      return thread;
    });
  }

  public synchronized void start() {
    if (this.running
        || this.events.isShutdown()
        || this.commands.isShutdown()
        || this.worker != null) {
      return;
    }

    this.status = ConnectionStatus.CONNECTING;
    this.running = true;

    this.worker = new Thread(() -> {
      try {
        this.run();
      } finally {
        this.connected = false;
        this.running = false;
      }
    }, "Discord-Client");

    this.worker.setDaemon(true);
    this.worker.start();
  }

  public synchronized void stop() {
    this.running = false;
    this.connected = false;
    this.status = ConnectionStatus.DISCONNECTED;

    this.events.shutdownNow();
    this.commands.shutdownNow();

    RpcConnection connection = this.connection;

    if (connection != null) {
      connection.close();
    }

    if (this.worker != null) {
      this.worker.interrupt();
      this.worker = null;
    }
  }

  public ConnectionStatus getStatus() {
    return this.status;
  }

  public boolean isConnected() {
    return this.connected;
  }

  public boolean isRunning() {
    return this.running;
  }

  public void toggleMute() {
    this.runCommand(
        "toggle microphone mute",
        VoiceControls::toggleMute
    );
  }

  public void toggleDeafen() {
    this.runCommand(
        "toggle deafen",
        VoiceControls::toggleDeafen
    );
  }

  public VoiceTracker getTracker() {
    return this.tracker;
  }

  private void run() {
    if (!this.credentials.clientId().matches("[0-9]{17,20}")) {
      this.logger.warn(
          "Invalid LabyCord application ID."
      );

      this.status = ConnectionStatus.INVALID_APPLICATION;
      this.running = false;
      return;
    }

    boolean failureLogged = false;
    long retrySeconds = RECONNECT_SECONDS;

    while (this.running) {
      long waitSeconds = RECONNECT_SECONDS;

      try {
        this.status = ConnectionStatus.CONNECTING;
        this.runSession();

        failureLogged = false;
        retrySeconds = RECONNECT_SECONDS;
        if (this.running) {
          this.status = ConnectionStatus.RETRYING;
        }

      } catch (DiscordException exception) {
        this.status = ConnectionStatus.failure(this.status, exception);
        this.logger.warn(
            "Discord rejected the connection (code "
                + exception.getCode()
                + ")."
        );

        this.running = false;
        return;

      } catch (IOException exception) {
        this.status = ConnectionStatus.failure(this.status, exception);
        if (!failureLogged) {
          this.logger.warn(
              "Discord connection failed (" + this.status.key()
                  + "). Retrying every "
                  + RECONNECT_SECONDS
                  + " seconds."
          );

          failureLogged = true;
        }

      } catch (InterruptedException exception) {
        Thread.currentThread().interrupt();
        return;

      } catch (RuntimeException exception) {
        this.status = ConnectionStatus.RETRYING;
        this.logger.error(
            "Unexpected Discord connection failure. "
                + "Retrying in "
                + retrySeconds
                + " seconds.",
            exception
        );

        waitSeconds = retrySeconds;

        retrySeconds = Math.min(
            retrySeconds * 2,
            MAX_RETRY_SECONDS
        );
      }

      if (!this.running || !this.pause(waitSeconds)) {
        return;
      }
    }
  }

  private void runSession()
      throws IOException, InterruptedException {

    RpcConnection connection = new RpcConnection(
        IpcTransports.open(),
        this.logger,
        this::onEvent
    );

    this.connection = connection;

    try {
      if (!this.running) {
        return;
      }

      this.status = ConnectionStatus.HANDSHAKING;
      connection.start();

      connection.handshake(
          this.credentials.clientId().trim()
      );

      this.status = ConnectionStatus.AUTHENTICATING;
      JsonObject user =
          this.authenticator.authenticate(connection);

      if (!this.running) {
        return;
      }

      this.status = ConnectionStatus.SUBSCRIBING;
      this.tracker.attach(
          connection,
          user == null ? null : Json.string(user, "id")
      );

      this.controls = new VoiceControls(connection);
      this.connected = true;
      this.status = ConnectionStatus.CONNECTED;
      this.logger.info("Discord voice integration connected.");

      connection.awaitClosed();

      if (this.running) {
        this.logger.info(
            "Discord connection lost."
        );
      }

    } finally {
      this.connected = false;
      this.controls = null;
      if (this.status == ConnectionStatus.CONNECTED) {
        this.status = ConnectionStatus.RETRYING;
      }

      this.tracker.detach();

      connection.close();

      this.connection = null;
    }
  }

  private void runCommand(
      String description,
      VoiceAction action
  ) {
    VoiceControls target = this.controls;

    if (!this.connected || target == null) {
      return;
    }

    try {
      this.commands.execute(() -> {
        try {
          action.run(target);

        } catch (IOException exception) {
          this.logger.warn(
              "Could not "
                  + description
                  + " (" + exception.getClass().getSimpleName() + ")."
          );

        } catch (InterruptedException exception) {
          Thread.currentThread().interrupt();

        } catch (RuntimeException exception) {
          this.logger.error(
              "Failed to " + description,
              exception
          );
        }
      });

    } catch (RuntimeException exception) {
      // The executor has been shut down.
    }
  }

  private interface VoiceAction {

    void run(VoiceControls controls)
        throws IOException, InterruptedException;
  }

  private void onEvent(String event, JsonObject data) {
    try {
      this.events.execute(
          () -> this.handleEvent(event, data)
      );

    } catch (RuntimeException exception) {
      // The executor has been shut down.
    }
  }

  private void handleEvent(
      String event,
      JsonObject data
  ) {
    try {
      this.tracker.handle(event, data);

    } catch (IOException exception) {
      this.logger.warn(
          "Discord voice event failed (" + exception.getClass().getSimpleName() + ")."
      );

    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();

    } catch (RuntimeException exception) {
      this.logger.error(
          "Discord voice event failed.",
          exception
      );
    }
  }

  private boolean pause(long seconds) {
    try {
      Thread.sleep(seconds * 1000L);
      return true;

    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      return false;
    }
  }

}
