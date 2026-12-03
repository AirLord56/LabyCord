package com.discordvoice.core.chat;

import com.discordvoice.core.DiscordVoice;
import com.discordvoice.core.DiscordVoiceConfiguration;
import com.discordvoice.core.voice.VoiceEvent;
import com.discordvoice.core.voice.VoiceEventFilter;
import com.discordvoice.core.voice.VoiceEventListener;
import com.discordvoice.core.voice.VoiceEventType;
import net.labymod.api.Laby;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.format.NamedTextColor;
import net.labymod.api.util.ThreadSafe;
import net.labymod.api.client.component.format.TextColor;

/**
 * Displays optional voice event notifications in the game chat.
 */
public class ChatNotifier implements VoiceEventListener {

  private static final long COOLDOWN_MILLIS = 5000L;
  private static final String KEY_PREFIX = "discordvoice.chat.";

  private final DiscordVoice addon;
  private final VoiceEventFilter filter = new VoiceEventFilter(COOLDOWN_MILLIS);

  public ChatNotifier(DiscordVoice addon) {
    this.addon = addon;
  }

  @Override
  public void onVoiceEvent(VoiceEvent event) {
    DiscordVoiceConfiguration configuration = this.addon.configuration();
    if (!configuration.chatMessages().get() || !this.isEnabled(configuration, event)) {
      return;
    }

    if (event.self() && !configuration.chatOwnActions().get()) {
      return;
    }

    if (!this.filter.allow(event, System.currentTimeMillis())) {
      return;
    }

    Component message = this.buildMessage(event);
    ThreadSafe.executeOnRenderThread(() -> {
      try {
        Laby.references().chatExecutor().displayClientMessage(message);
      } catch (RuntimeException exception) {
        this.addon.logger().warn("LabyCord chat notification failed ({})",
            exception.getClass().getSimpleName());
      }
    });
  }

  private boolean isEnabled(DiscordVoiceConfiguration configuration, VoiceEvent event) {
    return switch (event.type()) {
      case JOIN -> configuration.chatJoin().get();
      case LEAVE -> configuration.chatLeave().get();
      case MUTE, UNMUTE -> configuration.chatMute().get();
      case DEAFEN, UNDEAFEN -> configuration.chatDeafen().get();
    };
  }

  private Component buildMessage(VoiceEvent event) {
    Component prefix = Component.text("[Discord] ").color(NamedTextColor.BLUE);
    Component name = (event.userName() == null || event.userName().isBlank()
        ? Component.translatable("discordvoice.hudWidget.discordVoice.unknownUser")
        : Component.text(event.userName())).color(NamedTextColor.WHITE);
    Component action = Component.translatable(KEY_PREFIX + keyOf(event.type()))
        .color(colorOf(event.type()));
    return prefix.append(name).append(action);
  }

  private static String keyOf(VoiceEventType type) {
    return switch (type) {
      case JOIN -> "join";
      case LEAVE -> "leave";
      case MUTE -> "mute";
      case UNMUTE -> "unmute";
      case DEAFEN -> "deafen";
      case UNDEAFEN -> "undeafen";
    };
  }

  private static TextColor colorOf(VoiceEventType type) {
    return switch (type) {
      case JOIN -> NamedTextColor.GREEN;
      case LEAVE -> NamedTextColor.GRAY;
      case MUTE, DEAFEN -> NamedTextColor.RED;
      case UNMUTE, UNDEAFEN -> NamedTextColor.GOLD;
    };
  }
}
