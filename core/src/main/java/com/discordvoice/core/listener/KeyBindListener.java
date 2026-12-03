package com.discordvoice.core.listener;

import com.discordvoice.core.DiscordVoice;
import com.discordvoice.core.DiscordVoiceConfiguration;
import com.discordvoice.core.client.DiscordClient;
import net.labymod.api.Laby;
import net.labymod.api.client.gui.screen.key.Key;
import net.labymod.api.event.Subscribe;
import net.labymod.api.event.client.input.KeyEvent;

/**
 * Discord mute and deafen shortcuts. Unassigned keys remain inactive.
 */
public class KeyBindListener {

  private final DiscordVoice addon;

  public KeyBindListener(DiscordVoice addon) {
    this.addon = addon;
  }

  @Subscribe
  public void onKey(KeyEvent event) {
    if (event.state() != KeyEvent.State.PRESS || Laby.references().chatAccessor().isChatOpen()) {
      return;
    }

    DiscordClient client = this.addon.getClient();
    if (client == null) {
      return;
    }

    DiscordVoiceConfiguration configuration = this.addon.configuration();
    Key key = event.key();
    if (isAssigned(configuration.muteKey().get()) && key == configuration.muteKey().get()) {
      client.toggleMute();
    } else if (isAssigned(configuration.deafenKey().get())
        && key == configuration.deafenKey().get()) {
      client.toggleDeafen();
    }
  }

  private static boolean isAssigned(Key key) {
    return key != null && key != Key.NONE;
  }
}
