package com.discordvoice.core.discord;

import com.google.gson.JsonObject;

public interface RpcEventListener {

  void onEvent(String event, JsonObject data);
}
