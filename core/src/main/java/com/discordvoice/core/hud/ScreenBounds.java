package com.discordvoice.core.hud;

import net.labymod.api.Laby;

/**
 * Game screen dimensions in HUD coordinates.
 */
public final class ScreenBounds {

  private ScreenBounds() {
  }

  public static float height() {
    return Laby.labyAPI().minecraft().minecraftWindow().getScaledHeight();
  }
}
