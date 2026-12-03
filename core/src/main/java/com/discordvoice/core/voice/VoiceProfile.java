package com.discordvoice.core.voice;

/** Profile snapshot supplied by Discord. Missing fields are distinct from explicit nulls. */
public record VoiceProfile(String nickname, String globalName, String username, String avatar) {

  public String displayName() {
    if (nickname != null && !nickname.isBlank()) {
      return nickname;
    }
    if (globalName != null && !globalName.isBlank()) {
      return globalName;
    }
    return username == null ? "" : username;
  }
}
