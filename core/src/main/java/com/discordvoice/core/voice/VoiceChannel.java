package com.discordvoice.core.voice;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A voice channel with copy-on-write membership for concurrent render reads.
 */
public class VoiceChannel {

  private final String id;
  private final String name;
  private final CopyOnWriteArrayList<VoiceUser> users;

  public VoiceChannel(String id, String name) {
    this.id = id;
    this.name = name;
    this.users = new CopyOnWriteArrayList<>();
  }

  public String getId() {
    return this.id;
  }

  public String getName() {
    return this.name;
  }

  public List<VoiceUser> getUsers() {
    return Collections.unmodifiableList(this.users);
  }

  public VoiceUser getUser(String userId) {
    for (VoiceUser user : this.users) {
      if (user.getId().equals(userId)) {
        return user;
      }
    }

    return null;
  }

  public void addUser(VoiceUser user) {
    this.users.removeIf(existing -> existing.getId().equals(user.getId()));
    this.users.add(user);
  }

  /** Replace a participant in place; the tracker serializes writes to the channel. */
  public void replaceUser(VoiceUser current, VoiceUser replacement) {
    if (!current.getId().equals(replacement.getId())) {
      throw new IllegalArgumentException("Participant ID mismatch");
    }
    int index = this.users.indexOf(current);
    if (index >= 0) {
      this.users.set(index, replacement);
    }
  }

  public VoiceUser removeUser(String userId) {
    VoiceUser user = this.getUser(userId);
    if (user != null) {
      this.users.remove(user);
    }

    return user;
  }
}
