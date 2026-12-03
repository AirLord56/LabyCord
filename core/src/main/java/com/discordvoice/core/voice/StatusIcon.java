package com.discordvoice.core.voice;

import java.util.List;

/**
 * Voice status icons distinguish user-controlled and server-enforced states.
 */
public enum StatusIcon {
  MIC_SELF,
  MIC_SERVER,
  HEADPHONES_SELF,
  HEADPHONES_SERVER;

  // Shared immutable icon combinations.
  private static final List<StatusIcon> NONE = List.of();
  private static final List<StatusIcon> MIC_SELF_ONLY = List.of(MIC_SELF);
  private static final List<StatusIcon> MIC_SERVER_ONLY = List.of(MIC_SERVER);
  private static final List<StatusIcon> HEADPHONES_SELF_ONLY = List.of(HEADPHONES_SELF);
  private static final List<StatusIcon> HEADPHONES_SERVER_ONLY = List.of(HEADPHONES_SERVER);
  private static final List<StatusIcon> BOTH_SELF = List.of(MIC_SELF, HEADPHONES_SELF);
  private static final List<StatusIcon> BOTH_SERVER = List.of(MIC_SERVER, HEADPHONES_SERVER);
  private static final List<StatusIcon> MIC_SELF_HEADPHONES_SERVER =
      List.of(MIC_SELF, HEADPHONES_SERVER);
  private static final List<StatusIcon> MIC_SERVER_HEADPHONES_SELF =
      List.of(MIC_SERVER, HEADPHONES_SELF);

  /**
   * Returns immutable icon combinations with microphone before headphones.
   */
  public static List<StatusIcon> of(VoiceUser user) {
    boolean muted = user.isMuted();
    boolean serverMuted = muted && user.isServerMuted();
    boolean deafened = user.isDeafened();
    boolean serverDeafened = deafened && user.isServerDeafened();

    if (!muted) {
      if (!deafened) {
        return NONE;
      }
      return serverDeafened ? HEADPHONES_SERVER_ONLY : HEADPHONES_SELF_ONLY;
    }
    if (!deafened) {
      return serverMuted ? MIC_SERVER_ONLY : MIC_SELF_ONLY;
    }
    if (serverMuted) {
      return serverDeafened ? BOTH_SERVER : MIC_SERVER_HEADPHONES_SELF;
    }
    return serverDeafened ? MIC_SELF_HEADPHONES_SERVER : BOTH_SELF;
  }
}
