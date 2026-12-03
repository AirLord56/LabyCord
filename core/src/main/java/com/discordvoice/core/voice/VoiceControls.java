package com.discordvoice.core.voice;

import com.discordvoice.core.discord.Json;
import com.discordvoice.core.discord.RpcConnection;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;

/**
 * Toggles microphone mute and deafen through Discord RPC.
 */
public class VoiceControls {

  private final RpcConnection connection;

  public VoiceControls(RpcConnection connection) {
    this.connection = connection;
  }

  public void toggleMute() throws IOException, InterruptedException {
    this.toggle("mute");
  }

  public void toggleDeafen() throws IOException, InterruptedException {
    this.toggle("deaf");
  }

  private void toggle(String setting) throws IOException, InterruptedException {
    JsonElement current = this.connection.request("GET_VOICE_SETTINGS", null);
    boolean enabled = current.isJsonObject() && Json.bool(current.getAsJsonObject(), setting);

    JsonObject args = new JsonObject();
    args.addProperty(setting, !enabled);
    this.connection.request("SET_VOICE_SETTINGS", args);
  }
}
