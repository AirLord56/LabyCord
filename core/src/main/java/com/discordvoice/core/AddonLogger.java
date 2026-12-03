package com.discordvoice.core;

import com.discordvoice.core.discord.DiscordLogger;

/**
 * Writes sanitized connection diagnostics to the game log.
 */
public class AddonLogger implements DiscordLogger {

  private static final String FORMAT = "{}";

  private final DiscordVoice addon;

  public AddonLogger(DiscordVoice addon) {
    this.addon = addon;
  }

  @Override
  public void info(String message) {
    this.addon.logger().info(FORMAT, message);
  }

  @Override
  public void warn(String message) {
    this.addon.logger().warn(FORMAT, message);
  }

  @Override
  public void error(String message, Throwable throwable) {
    this.addon.logger().error(FORMAT, message + " (" + throwable.getClass().getSimpleName() + ")");
  }

  @Override
  public void debug(String message) {
    if (this.addon.configuration().debug().get()) {
      this.addon.logger().info(FORMAT, message);
    }
  }
}
