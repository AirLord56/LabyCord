package com.discordvoice.core.voice;

import java.util.Locale;
import java.util.Objects;
import java.util.StringJoiner;
import java.util.regex.Pattern;

/** Edits local links without dropping unrelated or legacy entries. */
public final class MinecraftLinkEntries {
  private static final Pattern NICK = Pattern.compile("[A-Za-z0-9_]{3,16}");
  private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_.]{2,32}");
  private static final Pattern ID = Pattern.compile("[0-9]{17,20}");
  private static final Pattern SEPARATOR = Pattern.compile("[,;\\n]");

  private MinecraftLinkEntries() {}

  public static String normalize(String value) {
    return value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
  }

  public static boolean validNick(String nick) {
    return nick != null && NICK.matcher(nick).matches();
  }

  public static boolean validDiscordKey(String key) {
    return key != null && (ID.matcher(key).matches()
        || (USERNAME.matcher(key).matches() && !key.contains("..")));
  }

  public static String remove(String current, String key) {
    String normalized = normalize(key);
    StringJoiner result = new StringJoiner(",");
    if (current != null) {
      for (String entry : SEPARATOR.split(current)) {
        String value = entry.strip();
        if (value.isEmpty()) continue;
        int separator = value.indexOf('=');
        if (separator >= 0 && normalize(value.substring(0, separator)).equals(normalized)) {
          continue;
        }
        result.add(value);
      }
    }
    return result.toString();
  }

  public static boolean contains(String current, String key) {
    String normalized = normalize(key);
    if (current == null || normalized.isEmpty()) return false;
    for (String entry : SEPARATOR.split(current)) {
      int separator = entry.indexOf('=');
      if (separator >= 0 && normalize(entry.substring(0, separator)).equals(normalized)) return true;
    }
    return false;
  }

  public static String put(String current, String key, String nick) {
    String rest = remove(current, key);
    return (rest.isEmpty() ? "" : rest + ",") + normalize(key) + "=" + nick;
  }

  /** Rename an existing link, refusing to overwrite a different link. */
  public static String edit(String current, String oldKey, String newKey, String nick) {
    String oldNormalized = normalize(oldKey);
    String newNormalized = normalize(newKey);
    if (!contains(current, oldNormalized)) throw new IllegalArgumentException("notFound");
    if (!Objects.equals(oldNormalized, newNormalized) && contains(current, newNormalized)) {
      throw new IllegalArgumentException("duplicate");
    }
    return put(remove(current, oldNormalized), newNormalized, nick);
  }
}
