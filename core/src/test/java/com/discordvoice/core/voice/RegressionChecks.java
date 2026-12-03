package com.discordvoice.core.voice;

import com.discordvoice.core.client.ConnectionStatus;
import com.discordvoice.core.discord.DiscordException;
import com.discordvoice.core.discord.RpcTimeoutException;
import com.discordvoice.core.discord.StoredToken;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/** Dependency-free checks for voice and HUD logic. */
public final class RegressionChecks {
  private static int checks;

  public static void main(String[] args) throws Exception {
    VoiceUser user = new VoiceUser("123", "Name", "username", "a_hash", true);
    MinecraftLinks empty = MinecraftLinks.parse("");
    MinecraftLinks links = MinecraftLinks.parse("123=Manual,username=ByName,Name=ByDisplay");
    for (boolean heads : new boolean[]{false, true}) {
      for (boolean avatars : new boolean[]{false, true}) {
        HeadSource.Kind fallback = avatars ? HeadSource.Kind.AVATAR : HeadSource.Kind.NONE;
        equal(heads ? HeadSource.Kind.SKIN : fallback,
            HeadResolver.resolve(user, links, "OwnName", heads, avatars).kind());
        equal(heads ? HeadSource.Kind.SKIN : fallback,
            HeadResolver.resolve(user, empty, "OwnName", heads, avatars).kind());
        equal(fallback, HeadResolver.resolve(user, empty, null, heads, avatars).kind());
        VoiceUser withoutAvatar = new VoiceUser("456", "Other", null, false);
        equal(HeadSource.Kind.NONE, HeadResolver.resolve(withoutAvatar, empty, null, heads, avatars).kind());
      }
    }
    equal("Manual", links.find(user));
    equal("ByName", MinecraftLinks.parse("username=ByName,Name=ByDisplay").find(user));
    equal("ByDisplay", MinecraftLinks.parse("Name=ByDisplay").find(user));
    equal(true, HeadResolver.resolve(user, links, "OwnName").url().contains("/Manual/head?size=64"));
    equal(true, HeadResolver.resolve(user, empty).url().contains("/123/a_hash.png?size=64"));
    equal(HeadSource.Kind.NONE, HeadResolver.resolve(new VoiceUser("123", "X", "bad/path", false), empty).kind());
    String renamed = MinecraftLinkEntries.edit("legacy display=Other,abc=Steve", "abc", "def", "Alex");
    equal("legacy display=Other,def=Alex", renamed);
    equal("legacy display=Other", MinecraftLinkEntries.remove(renamed, "DEF"));
    boolean duplicate = false;
    try { MinecraftLinkEntries.edit("abc=Steve,def=Alex", "abc", "def", "Other"); }
    catch (IllegalArgumentException ex) { duplicate = "duplicate".equals(ex.getMessage()); }
    equal(true, duplicate);
    equal(false, MinecraftLinkEntries.validNick("bad/name"));
    equal(false, MinecraftLinkEntries.validDiscordKey("a..b"));

    for (int mask = 0; mask < 16; mask++) {
      boolean sm = (mask & 1) != 0, sd = (mask & 2) != 0;
      boolean mm = (mask & 4) != 0, md = (mask & 8) != 0;
      user.setVoiceState(sm, sd, mm, md);
      List<StatusIcon> expected = new ArrayList<>();
      if (sm || mm) expected.add(mm ? StatusIcon.MIC_SERVER : StatusIcon.MIC_SELF);
      if (sd || md) expected.add(md ? StatusIcon.HEADPHONES_SERVER : StatusIcon.HEADPHONES_SELF);
      equal(expected, StatusIcon.of(user));
      equal(true, StatusIcon.of(user) == StatusIcon.of(user));
    }
    user.setVoiceState(true, false, false, true);
    user.setSpeaking(true);
    long last = user.getLastSpokeAt();
    VoiceUser replacement = user.withProfile(new VoiceProfile(null, "New Name", "newuser", "new_hash"));
    equal("New Name", replacement.getName());
    equal("newuser", replacement.getUsername());
    equal("new_hash", replacement.getAvatar());
    equal(true, replacement.isSelf() && replacement.isSpeaking() && replacement.isSelfMuted() && replacement.isServerDeafened());
    equal(last, replacement.getLastSpokeAt());
    equal(true, replacement == replacement.withProfile(replacement.getProfile()));
    equal("Name", user.getName());
    equal("user", new VoiceProfile("", "", "user", null).displayName());
    equal("", new VoiceProfile(null, null, null, null).displayName());
    VoiceChannel channel = new VoiceChannel("id", "Channel");
    VoiceUser other = new VoiceUser("456", "A", null, false);
    channel.addUser(user); channel.addUser(other);
    channel.replaceUser(user, replacement);
    equal(List.of(replacement, other), channel.getUsers());
    equal(replacement, channel.getUser("123"));
    equal(List.of(replacement), VoiceListSelector.select(channel.getUsers(), 1, true, last));
    equal(List.of(other, replacement), VoiceListSelector.select(channel.getUsers(), 2, true, last));
    equal(1, ListFitter.fit(6, 6, 30, 12, 16, 8));
    equal(3, ListFitter.fit(10, 6, 70, 12, 16, 8));
    equal("abc...", NameFormatter.truncate("abcdefghij", 6));
    equal("😀a...", NameFormatter.truncate("😀abcdefgh", 5));
    equal(null, NameFormatter.sanitize(null));
    Random random = new Random(42);
    for (int i = 0; i < 256; i++) {
      StringBuilder input = new StringBuilder();
      for (int j = 0; j < 20; j++) input.append((char) random.nextInt(65536));
      input.append("§a\u0000😀 ");
      String reference = input.toString().replaceAll("[\\p{Cc}§]", "").strip();
      equal(reference, NameFormatter.sanitize(input.toString()));
    }
    VoiceEvent event = new VoiceEvent(VoiceEventType.MUTE, "123", "Name", false);
    VoiceEventFilter filter = new VoiceEventFilter(5000);
    equal(true, filter.allow(event, 0)); equal(false, filter.allow(event, 4999)); equal(true, filter.allow(event, 5000));
    StoredToken token = new StoredToken("secretAccess", "secretRefresh", System.currentTimeMillis() + 120000);
    equal(false, token.isExpired()); equal(true, token.canRefresh());
    equal(false, token.toString().contains("secret"));
    equal(true, new StoredToken("x", "", 0).isExpired());
    equal(false, new StoredToken("x", null, 0).canRefresh());
    equal(ConnectionStatus.AUTHORIZATION_REQUIRED, ConnectionStatus.failure(ConnectionStatus.AUTHENTICATING, new DiscordException(-4, "secret")));
    equal(ConnectionStatus.AUTHORIZATION_TIMEOUT, ConnectionStatus.failure(ConnectionStatus.AUTHENTICATING, new DiscordException(-2, "secret")));
    equal(ConnectionStatus.AUTHORIZATION_REJECTED, ConnectionStatus.failure(ConnectionStatus.AUTHENTICATING, new DiscordException(400, "secret")));
    equal(ConnectionStatus.RPC_REJECTED, ConnectionStatus.failure(ConnectionStatus.SUBSCRIBING, new DiscordException(4000, "secret")));
    equal(ConnectionStatus.IPC_UNAVAILABLE, ConnectionStatus.failure(ConnectionStatus.CONNECTING, new IOException("path")));
    equal(ConnectionStatus.RETRYING, ConnectionStatus.failure(ConnectionStatus.HANDSHAKING, new IOException("path")));
    equal(ConnectionStatus.TIMED_OUT, ConnectionStatus.failure(ConnectionStatus.SUBSCRIBING, new RpcTimeoutException("timeout")));
    System.out.println("Core regression checks: " + checks);
  }

  static void equal(Object expected, Object actual) {
    checks++;
    if (!Objects.equals(expected, actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
  }
}
