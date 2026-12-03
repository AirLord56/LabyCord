package com.discordvoice.core.discord;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Reads optional Discord JSON fields without assuming they exist.
 */
public final class Json {

  private Json() {
  }

  public static String string(JsonObject object, String key) {
    JsonElement element = object == null ? null : object.get(key);
    if (element == null || !element.isJsonPrimitive()) {
      return null;
    }

    return element.getAsString();
  }

  public static boolean bool(JsonObject object, String key) {
    JsonElement element = object == null ? null : object.get(key);
    return element != null && element.isJsonPrimitive() && element.getAsBoolean();
  }

  public static JsonObject object(JsonObject object, String key) {
    JsonElement element = object == null ? null : object.get(key);
    if (element == null || !element.isJsonObject()) {
      return null;
    }

    return element.getAsJsonObject();
  }
}
