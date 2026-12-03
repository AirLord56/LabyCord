package com.discordvoice.core.voice;

import java.util.regex.Pattern;

/**
 * Resolves image sources using local account links and the selected HUD settings.
 * The Minecraft username is required by the skin renderer to retrieve the selected head.
 * Discord avatar IDs and hashes are required to retrieve the selected Discord profile image.
 * Requests occur only when the corresponding image feature is used.
 */
public final class HeadResolver {
  private static final String SKIN_URL = "https://skinrender.dev/render/%s/head?size=64&overlay=true&hat=true";
  private static final String AVATAR_URL = "https://cdn.discordapp.com/avatars/%s/%s.png?size=64";

  private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9_]+");
  private static final Pattern MINECRAFT_NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");

  private HeadResolver() {
  }

  public static HeadSource resolve(VoiceUser user, MinecraftLinks links) {
    return resolve(user, links, null);
  }

  public static HeadSource resolve(VoiceUser user, MinecraftLinks links, String ownMinecraftName) {
    return resolve(user, links, ownMinecraftName, true, true);
  }

  public static HeadSource resolve(VoiceUser user, MinecraftLinks links, String ownMinecraftName,
      boolean showHeads, boolean showDiscordAvatars) {
    if (showHeads) {
      String minecraft = links.find(user);
      if (minecraft == null && user.isSelf() && ownMinecraftName != null
          && MINECRAFT_NAME.matcher(ownMinecraftName).matches()) {
        minecraft = ownMinecraftName;
      }
      if (minecraft != null) {
        return new HeadSource(HeadSource.Kind.SKIN, SKIN_URL.formatted(minecraft));
      }
    }
    return showDiscordAvatars ? resolveAvatar(user) : HeadSource.NONE;
  }

  private static HeadSource resolveAvatar(VoiceUser user) {
    String avatar = user.getAvatar();
    if (avatar != null && !avatar.isBlank() && isSafeId(user.getId()) && isSafeId(avatar)) {
      return new HeadSource(HeadSource.Kind.AVATAR, AVATAR_URL.formatted(user.getId(), avatar));
    }

    return HeadSource.NONE;
  }

  private static boolean isSafeId(String value) {
    return value != null && SAFE_ID.matcher(value).matches();
  }
}
