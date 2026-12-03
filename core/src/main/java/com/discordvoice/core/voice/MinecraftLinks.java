package com.discordvoice.core.voice;

import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Local Discord-to-Minecraft links stored as comma-separated {@code discord=minecraft}
 * entries. Discord IDs, usernames and legacy display names are supported.
 */
public class MinecraftLinks {

  private static final Pattern MINECRAFT_NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");

  private static final Pattern SEPARATOR = Pattern.compile("[,;\\n]");

  private final Map<String, String> links;

  private MinecraftLinks(Map<String, String> links) {
    this.links = Collections.unmodifiableMap(new LinkedHashMap<>(links));
  }

  public static MinecraftLinks parse(String text) {
    Map<String, String> links = new LinkedHashMap<>();
    if (text != null) {
      for (String entry : SEPARATOR.split(text)) {
        int separator = entry.indexOf('=');
        if (separator < 0) {
          continue;
        }

        String discord = entry.substring(0, separator).strip().toLowerCase(Locale.ROOT);
        String minecraft = entry.substring(separator + 1).strip();
        if (!discord.isEmpty() && MINECRAFT_NAME.matcher(minecraft).matches()) {
          links.put(discord, minecraft);
        }
      }
    }

    return new MinecraftLinks(links);
  }

  public Map<String, String> entries() {
    return this.links;
  }

  public String find(VoiceUser user) {
    String minecraft = this.findByKey(user.getId());
    if (minecraft != null) {
      return minecraft;
    }
    minecraft = this.findByKey(user.getUsername());
    return minecraft != null ? minecraft : this.findByKey(user.getName());
  }

  private String findByKey(String key) {
    return key == null ? null : this.links.get(key.toLowerCase(Locale.ROOT));
  }
}
