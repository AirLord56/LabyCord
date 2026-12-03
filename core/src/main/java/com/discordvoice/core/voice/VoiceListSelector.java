package com.discordvoice.core.voice;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Selects participants within the visible HUD row limit.
 */
public final class VoiceListSelector {

  private static final int PRIORITY_SPEAKING = 0;
  private static final int PRIORITY_SELF = 1;
  private static final int PRIORITY_OTHER = 2;
  private static final long RECENT_SPEAKER_MILLIS = 3000L;

  private VoiceListSelector() {
  }

  /**
   * Returns up to {@code limit} participants in alphabetical order. If prioritization is enabled,
   * current and recent speakers take precedence, followed by the local user.
   */
  public static List<VoiceUser> select(
      Collection<VoiceUser> users,
      int limit,
      boolean speakersFirst
  ) {
    return select(users, limit, speakersFirst, System.currentTimeMillis());
  }

  public static List<VoiceUser> select(
      Collection<VoiceUser> users,
      int limit,
      boolean speakersFirst,
      long now
  ) {
    List<VoiceUser> ordered = new ArrayList<>(users);
    ordered.sort(Comparator.comparing(VoiceUser::getName, String.CASE_INSENSITIVE_ORDER));
    if (ordered.size() <= limit) {
      return ordered;
    }

    List<VoiceUser> byPriority = new ArrayList<>(ordered);
    if (speakersFirst) {
      byPriority.sort(Comparator.comparingInt(user -> priority(user, now)));
    }

    Set<VoiceUser> chosen = new HashSet<>(byPriority.subList(0, Math.max(limit, 0)));
    ordered.removeIf(user -> !chosen.contains(user));
    return ordered;
  }

  private static int priority(VoiceUser user, long now) {
    boolean recentlySpoke = now - user.getLastSpokeAt() <= RECENT_SPEAKER_MILLIS;
    if (user.isSpeaking() || recentlySpoke) {
      return PRIORITY_SPEAKING;
    }

    return user.isSelf() ? PRIORITY_SELF : PRIORITY_OTHER;
  }
}
