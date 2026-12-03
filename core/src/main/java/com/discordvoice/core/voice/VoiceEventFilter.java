package com.discordvoice.core.voice;

import java.util.HashMap;
import java.util.Map;

/**
 * Rate-limits repeated voice notifications for each participant and event type.
 */
public class VoiceEventFilter {

  private static final int CLEANUP_THRESHOLD = 256;

  private final long cooldownMillis;
  private final Map<String, Long> lastSeen = new HashMap<>();

  public VoiceEventFilter(long cooldownMillis) {
    this.cooldownMillis = cooldownMillis;
  }

  public synchronized boolean allow(VoiceEvent event, long now) {
    if (this.lastSeen.size() > CLEANUP_THRESHOLD) {
      this.lastSeen.values().removeIf(time -> now - time >= this.cooldownMillis);
    }

    String key = event.userId() + ":" + event.type();
    Long previous = this.lastSeen.get(key);
    if (previous != null && now - previous < this.cooldownMillis) {
      return false;
    }

    this.lastSeen.put(key, now);
    return true;
  }
}
