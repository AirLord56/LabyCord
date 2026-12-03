package com.discordvoice.core.voice;

import com.discordvoice.core.discord.DiscordException;
import com.discordvoice.core.discord.DiscordLogger;
import com.discordvoice.core.discord.Json;
import com.discordvoice.core.discord.RpcConnection;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.List;

/**
 * Maintains the current voice channel from Discord RPC events.
 */
public class VoiceTracker {

  private static final String CHANNEL_SELECT_EVENT = "VOICE_CHANNEL_SELECT";
  private static final List<String> CHANNEL_EVENTS = List.of(
      "VOICE_STATE_CREATE",
      "VOICE_STATE_UPDATE",
      "VOICE_STATE_DELETE",
      "SPEAKING_START",
      "SPEAKING_STOP"
  );

  private final DiscordLogger logger;

  private RpcConnection connection;
  private String selfId;
  private String subscribedChannelId;
  private volatile VoiceChannel channel;
  private volatile VoiceEventListener listener;

  public VoiceTracker(DiscordLogger logger) {
    this.logger = logger;
  }

  public synchronized void attach(RpcConnection connection, String selfId)
      throws IOException, InterruptedException {
    this.connection = connection;
    this.selfId = selfId;
    this.subscribedChannelId = null;
    connection.subscribe(CHANNEL_SELECT_EVENT, null);
    this.loadCurrentChannel();
  }

  public synchronized void detach() {
    this.connection = null;
    this.subscribedChannelId = null;
    this.channel = null;
  }

  public void setListener(VoiceEventListener listener) {
    this.listener = listener;
  }

  public VoiceChannel getChannel() {
    return this.channel;
  }

  public synchronized void handle(String event, JsonObject data)
      throws IOException, InterruptedException {
    if (this.connection == null) {
      return;
    }

    switch (event) {
      case CHANNEL_SELECT_EVENT -> this.loadCurrentChannel();
      case "VOICE_STATE_CREATE" -> this.onUserJoined(data);
      case "VOICE_STATE_UPDATE" -> this.onStateUpdated(data);
      case "VOICE_STATE_DELETE" -> this.onUserLeft(data);
      case "SPEAKING_START" -> this.onSpeaking(data, true);
      case "SPEAKING_STOP" -> this.onSpeaking(data, false);
      default -> { }
    }
  }

  private void loadCurrentChannel() throws IOException, InterruptedException {
    VoiceChannel loaded = this.fetchChannel();
    if (loaded == null) {
      this.unsubscribeFrom(this.subscribedChannelId);
      this.subscribedChannelId = null;
      this.channel = null;
      this.logger.debug("No active voice channel.");
      return;
    }

    if (!loaded.getId().equals(this.subscribedChannelId)) {
      String previousId = this.subscribedChannelId;
      this.subscribeTo(loaded.getId());
      this.subscribedChannelId = loaded.getId();
      this.unsubscribeFrom(previousId);

      // Refresh membership after subscribing to avoid missing intervening events.
      VoiceChannel refreshed = this.fetchChannel();
      if (refreshed != null && refreshed.getId().equals(loaded.getId())) {
        loaded = refreshed;
      }
    }

    this.channel = loaded;
    this.logger.debug("Voice channel subscription synchronized.");
  }

  private VoiceChannel fetchChannel() throws IOException, InterruptedException {
    JsonElement response = this.connection.request("GET_SELECTED_VOICE_CHANNEL", null);
    if (!response.isJsonObject()) {
      return null;
    }

    return this.parseChannel(response.getAsJsonObject());
  }

  private void subscribeTo(String channelId) throws IOException, InterruptedException {
    JsonObject args = channelArguments(channelId);
    for (String event : CHANNEL_EVENTS) {
      this.connection.subscribe(event, args);
    }
  }

  private void unsubscribeFrom(String channelId) throws IOException, InterruptedException {
    if (channelId == null) {
      return;
    }

    JsonObject args = channelArguments(channelId);
    for (String event : CHANNEL_EVENTS) {
      try {
        this.connection.unsubscribe(event, args);
      } catch (DiscordException exception) {
        this.logger.debug("Voice event unsubscribe failed (code " + exception.getCode() + ").");
      }
    }
  }

  private static JsonObject channelArguments(String channelId) {
    JsonObject args = new JsonObject();
    args.addProperty("channel_id", channelId);
    return args;
  }

  private void onUserJoined(JsonObject data) {
    if (this.channel == null) {
      return;
    }

    VoiceUser user = this.parseUser(data);
    if (user == null || this.channel.getUser(user.getId()) != null) {
      return;
    }

    this.channel.addUser(user);
    this.emit(VoiceEventType.JOIN, user);
  }

  private void onUserLeft(JsonObject data) {
    if (this.channel == null) {
      return;
    }

    String id = VoiceUpdate.id(data);
    VoiceUser user = id == null ? null : this.channel.removeUser(id);
    if (user != null) {
      this.emit(VoiceEventType.LEAVE, user);
    }
  }

  private void onStateUpdated(JsonObject data) {
    if (this.channel == null) {
      return;
    }

    String id = VoiceUpdate.id(data);
    if (id == null) {
      return;
    }
    VoiceUser current = this.channel.getUser(id);
    if (current == null && Json.string(Json.object(data, "user"), "id") == null) {
      return;
    }
    VoiceUser updated = VoiceUpdate.parse(data, current, this.selfId);
    if (updated == null) {
      return;
    }
    if (current == null) {
      this.channel.addUser(updated);
      return;
    }

    VoiceUser participant = current.withProfile(updated.getProfile());
    boolean muteChanged = current.isMuted() != updated.isMuted();
    boolean deafenChanged = current.isDeafened() != updated.isDeafened();

    // Deafening may also mute the microphone; suppress the redundant notification.
    if (muteChanged && !(deafenChanged && updated.isMuted() == updated.isDeafened())) {
      boolean muted = updated.isMuted();
      this.emit(muted ? VoiceEventType.MUTE : VoiceEventType.UNMUTE, participant);
    }

    if (deafenChanged) {
      boolean deafened = updated.isDeafened();
      this.emit(deafened ? VoiceEventType.DEAFEN : VoiceEventType.UNDEAFEN, participant);
    }

    participant.copyVoiceStateFrom(updated);
    if (participant != current) {
      this.channel.replaceUser(current, participant);
    }
  }

  private void onSpeaking(JsonObject data, boolean speaking) {
    if (this.channel == null) {
      return;
    }

    VoiceUser user = this.channel.getUser(Json.string(data, "user_id"));
    if (user != null) {
      user.setSpeaking(speaking);
    }
  }

  private void emit(VoiceEventType type, VoiceUser user) {
    VoiceEventListener target = this.listener;
    if (target == null) {
      return;
    }

    try {
      target.onVoiceEvent(new VoiceEvent(type, user.getId(), user.getName(), user.isSelf()));
    } catch (RuntimeException exception) {
      this.logger.error("Voice notification failed.", exception);
    }
  }

  private VoiceChannel parseChannel(JsonObject data) {
    String id = Json.string(data, "id");
    if (id == null) {
      return null;
    }

    VoiceChannel channel = new VoiceChannel(
        id,
        channelName(data)
    );
    if (data.has("voice_states") && data.get("voice_states").isJsonArray()) {
      for (JsonElement entry : data.getAsJsonArray("voice_states")) {
        VoiceUser user = entry.isJsonObject() ? this.parseUser(entry.getAsJsonObject()) : null;
        if (user != null) {
          channel.addUser(user);
        }
      }
    }

    return channel;
  }

  private VoiceUser parseUser(JsonObject entry) {
    return Json.string(Json.object(entry, "user"), "id") == null
        ? null : VoiceUpdate.parse(entry, null, this.selfId);
  }

  private static String channelName(JsonObject data) {
    String name = NameFormatter.sanitize(Json.string(data, "name"));
    return name == null ? "" : name;
  }
}
