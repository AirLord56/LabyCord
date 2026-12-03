package com.discordvoice.core.voice;

import com.discordvoice.core.discord.Json;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

final class VoiceUpdate {

  private VoiceUpdate() {
  }

  static String id(JsonObject entry) {
    String id = Json.string(Json.object(entry, "user"), "id");
    return id == null ? Json.string(entry, "user_id") : id;
  }

  static VoiceUser parse(JsonObject entry, VoiceUser current, String selfId) {
    JsonObject account = Json.object(entry, "user");
    String id = id(entry);
    if (id == null) {
      return null;
    }
    VoiceProfile previous = current == null
        ? new VoiceProfile(null, null, null, null) : current.getProfile();
    VoiceProfile profile = new VoiceProfile(
        name(entry, "nick", previous.nickname()),
        name(account, "global_name", previous.globalName()),
        name(account, "username", previous.username()),
        field(account, "avatar", previous.avatar())
    );
    VoiceUser user = new VoiceUser(id, profile, id.equals(selfId));
    JsonObject state = Json.object(entry, "voice_state");
    user.setVoiceState(
        flag(state, "self_mute", current != null && current.isSelfMuted()),
        flag(state, "self_deaf", current != null && current.isSelfDeafened()),
        flag(state, "mute", current != null && current.isServerMuted()),
        flag(state, "deaf", current != null && current.isServerDeafened())
    );
    return user;
  }

  private static String name(JsonObject object, String key, String previous) {
    return NameFormatter.sanitize(field(object, key, previous));
  }

  private static String field(JsonObject object, String key, String previous) {
    JsonElement value = object == null ? null : object.get(key);
    if (value == null) {
      return previous;
    }
    if (value.isJsonNull()) {
      return null;
    }
    return value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
        ? value.getAsString() : previous;
  }

  private static boolean flag(JsonObject object, String key, boolean previous) {
    JsonElement value = object == null ? null : object.get(key);
    return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()
        ? value.getAsBoolean() : previous;
  }
}
