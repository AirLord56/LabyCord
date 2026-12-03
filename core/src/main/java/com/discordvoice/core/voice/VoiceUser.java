package com.discordvoice.core.voice;

/**
 * A voice participant with an immutable profile and volatile voice state shared between
 * the Discord event thread and the render thread.
 */
public class VoiceUser {

  private final String id;
  private final VoiceProfile profile;
  private final boolean self;

  private volatile boolean selfMuted;
  private volatile boolean selfDeafened;
  private volatile boolean serverMuted;
  private volatile boolean serverDeafened;
  private volatile boolean speaking;
  private volatile long lastSpokeAt;

  public VoiceUser(String id, String name, String avatar, boolean self) {
    this(id, name, name, avatar, self);
  }

  public VoiceUser(String id, String name, String username, String avatar, boolean self) {
    this(id, new VoiceProfile(name, null, username, avatar), self);
  }

  public VoiceUser(String id, VoiceProfile profile, boolean self) {
    this.id = id;
    this.profile = profile;
    this.self = self;
  }

  public VoiceProfile getProfile() {
    return this.profile;
  }

  /** Replace the immutable profile without resetting the speaking indicator or its timestamp. */
  public VoiceUser withProfile(VoiceProfile profile) {
    if (this.profile.equals(profile)) {
      return this;
    }
    VoiceUser replacement = new VoiceUser(this.id, profile, this.self);
    replacement.copyVoiceStateFrom(this);
    replacement.speaking = this.speaking;
    replacement.lastSpokeAt = this.lastSpokeAt;
    return replacement;
  }

  public String getId() {
    return this.id;
  }

  public String getName() {
    return this.profile.displayName();
  }

  public String getUsername() {
    return this.profile.username();
  }

  public String getAvatar() {
    return this.profile.avatar();
  }

  public boolean isSelf() {
    return this.self;
  }

  public boolean isMuted() {
    return this.selfMuted || this.serverMuted;
  }

  public boolean isDeafened() {
    return this.selfDeafened || this.serverDeafened;
  }

  public boolean isSelfMuted() {
    return this.selfMuted;
  }

  public boolean isSelfDeafened() {
    return this.selfDeafened;
  }

  public boolean isServerMuted() {
    return this.serverMuted;
  }

  public boolean isServerDeafened() {
    return this.serverDeafened;
  }

  public boolean isSpeaking() {
    return this.speaking;
  }

  public long getLastSpokeAt() {
    return this.lastSpokeAt;
  }

  public void setSpeaking(boolean speaking) {
    this.speaking = speaking;
    this.lastSpokeAt = System.currentTimeMillis();
  }

  public void setVoiceState(
      boolean selfMuted,
      boolean selfDeafened,
      boolean serverMuted,
      boolean serverDeafened
  ) {
    this.selfMuted = selfMuted;
    this.selfDeafened = selfDeafened;
    this.serverMuted = serverMuted;
    this.serverDeafened = serverDeafened;
  }

  public void copyVoiceStateFrom(VoiceUser other) {
    this.setVoiceState(
        other.selfMuted,
        other.selfDeafened,
        other.serverMuted,
        other.serverDeafened
    );
  }
}
