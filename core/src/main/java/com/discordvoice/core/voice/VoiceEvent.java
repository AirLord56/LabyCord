package com.discordvoice.core.voice;

/**
 * A participant join, leave, mute or deafen event.
 */
public record VoiceEvent(VoiceEventType type, String userId, String userName, boolean self) {
}
