package com.discordvoice.core.voice;

/**
 * Selected image source for a participant, or no image.
 */
public record HeadSource(Kind kind, String url) {

  public enum Kind {
    SKIN,
    AVATAR,
    NONE
  }

  public static final HeadSource NONE = new HeadSource(Kind.NONE, null);
}
