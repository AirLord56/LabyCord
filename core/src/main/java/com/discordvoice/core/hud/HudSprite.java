package com.discordvoice.core.hud;

import com.discordvoice.core.voice.StatusIcon;
import net.labymod.api.client.gui.icon.Icon;
import net.labymod.api.client.resources.ResourceLocation;

/**
 * HUD sprites from the 16 x 16 pixel texture grid.
 */
public enum HudSprite {
  FRAME(0, 0),
  FRAME_SPEAKING(1, 0),
  BACKGROUND(2, 0),
  MIC_SELF(3, 0),
  MIC_SERVER(4, 0),
  HEADPHONES_SELF(5, 0),
  HEADPHONES_SERVER(6, 0);

  private static final ResourceLocation RESOURCE_LOCATION = ResourceLocation.create(
      "discordvoice", "textures/ui.png"
  );

  private final int spriteX;
  private final int spriteY;
  private Icon icon;

  HudSprite(int spriteX, int spriteY) {
    this.spriteX = spriteX;
    this.spriteY = spriteY;
  }

  public static HudSprite of(StatusIcon statusIcon) {
    return switch (statusIcon) {
      case MIC_SELF -> MIC_SELF;
      case MIC_SERVER -> MIC_SERVER;
      case HEADPHONES_SELF -> HEADPHONES_SELF;
      case HEADPHONES_SERVER -> HEADPHONES_SERVER;
    };
  }

  public Icon icon() {
    if (this.icon == null) {
      this.icon = Icon.sprite16(RESOURCE_LOCATION, this.spriteX, this.spriteY);
    }

    return this.icon;
  }
}
