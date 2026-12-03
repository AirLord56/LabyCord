package com.discordvoice.core;

import com.discordvoice.core.chat.ChatNotifier;
import com.discordvoice.core.client.DiscordClient;
import com.discordvoice.core.hud.DiscordVoiceHudWidget;
import com.discordvoice.core.listener.ConfigurationSaveListener;
import com.discordvoice.core.listener.KeyBindListener;
import net.labymod.api.addon.LabyAddon;
import net.labymod.api.models.addon.annotation.AddonMain;
import net.labymod.api.util.concurrent.task.Task;

@AddonMain
public class DiscordVoice extends LabyAddon<DiscordVoiceConfiguration> {

  private static DiscordVoice instance;

  private final LocalTokenStore tokenStore = new LocalTokenStore(this);
  private volatile DiscordClient client;
  private volatile ConfigCredentials activeCredentials;

  @Override
  protected void enable() {
    instance = this;

    // Initialize secure storage independently of the enabled setting.
    this.tokenStore.initialize();

    this.registerSettingCategory();
    this.registerListener(new ConfigurationSaveListener(this));
    this.registerListener(new KeyBindListener(this));

    this.labyAPI().hudWidgetRegistry()
        .register(new DiscordVoiceHudWidget(this));

    Task.builderShutdown(this::stopClient).build();

    this.restartClient();
  }

  @Override
  protected Class<DiscordVoiceConfiguration> configurationClass() {
    return DiscordVoiceConfiguration.class;
  }

  public static DiscordVoice getInstance() {
    return instance;
  }

  public DiscordClient getClient() {
    return this.client;
  }

  LocalTokenStore tokenStore() {
    return this.tokenStore;
  }

  public boolean isCurrentCredentials(ConfigCredentials credentials) {
    return this.activeCredentials == credentials;
  }

  public synchronized void restartClient() {
    if (!this.configuration().enabled().get()) {
      this.stopClient();
      return;
    }

    if (this.client != null && this.client.isRunning()) {
      return;
    }

    this.stopClient();

    ConfigCredentials credentials =
        new ConfigCredentials(this, false);

    if (credentials.loadToken() != null) {
      this.startClient(credentials);
    }
  }

  public synchronized void connectDiscord() {
    if (!this.configuration().enabled().get()) {
      return;
    }

    if (this.client != null && this.client.isConnected()) {
      return;
    }

    this.stopClient();

    this.startClient(new ConfigCredentials(this, true));
  }

  public synchronized void unlinkDiscord() {
    this.stopClient();

    this.tokenStore.clear();
  }

  private void startClient(ConfigCredentials credentials) {
    this.activeCredentials = credentials;

    DiscordClient newClient =
        new DiscordClient(credentials, new AddonLogger(this));

    newClient.getTracker().setListener(new ChatNotifier(this));

    this.client = newClient;
    newClient.start();
  }

  private synchronized void stopClient() {
    this.activeCredentials = null;

    DiscordClient previousClient = this.client;
    this.client = null;

    if (previousClient != null) {
      previousClient.stop();
    }
  }
}
