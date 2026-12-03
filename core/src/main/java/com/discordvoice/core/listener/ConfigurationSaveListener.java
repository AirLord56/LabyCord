package com.discordvoice.core.listener;

import com.discordvoice.core.DiscordVoice;
import com.discordvoice.core.DiscordVoiceConfiguration;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.labymod.config.ConfigurationSaveEvent;

public class ConfigurationSaveListener {

  private final DiscordVoice addon;

  private boolean currentEnabled;

  public ConfigurationSaveListener(DiscordVoice addon) {
    this.addon = addon;

    DiscordVoiceConfiguration configuration =
        addon.configuration();

    this.currentEnabled = configuration.enabled().get();
  }

  @Subscribe
  public void onConfigurationSave(ConfigurationSaveEvent event) {

    DiscordVoiceConfiguration configuration =
        this.addon.configuration();

    boolean enabled = configuration.enabled().get();

    if (this.currentEnabled == enabled) {
      return;
    }

    this.currentEnabled = enabled;

    this.addon.restartClient();
  }
}
