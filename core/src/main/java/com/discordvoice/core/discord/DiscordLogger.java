package com.discordvoice.core.discord;

public interface DiscordLogger {

  void info(String message);

  void warn(String message);

  void error(String message, Throwable throwable);

  void debug(String message);
}
