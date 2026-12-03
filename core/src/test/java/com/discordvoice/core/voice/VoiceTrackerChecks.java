package com.discordvoice.core.voice;

import com.discordvoice.core.discord.DiscordLogger;
import com.discordvoice.core.discord.RpcConnection;
import com.discordvoice.core.discord.ipc.IpcTransport;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Exercises real tracker transitions and IPC cancellation with controlled inputs. */
public final class VoiceTrackerChecks {
  public static void main(String[] args) throws Exception {
    RecordingLogger log = new RecordingLogger();
    JsonObject original = account("123", "PrivateName", "PrivateUser", "PrivateAvatar");
    original.addProperty("nick", "PrivateNick");
    JsonObject state = new JsonObject();
    state.addProperty("self_mute", true);
    original.add("voice_state", state);
    JsonObject channel = new JsonObject();
    channel.addProperty("id", "PrivateChannelId");
    channel.addProperty("name", "PrivateChannelName");
    JsonArray users = new JsonArray(); users.add(original); channel.add("voice_states", users);
    RpcConnection fake = new RpcConnection(null, log, null) {
      @Override public JsonElement request(String command, JsonObject args) { return channel; }
      @Override public void subscribe(String event, JsonObject args) { }
      @Override public void unsubscribe(String event, JsonObject args) { }
    };
    VoiceTracker tracker = new VoiceTracker(log);
    List<VoiceEvent> events = new ArrayList<>(); tracker.setListener(events::add);
    tracker.attach(fake, "123");
    JsonObject unknown = new JsonObject(); unknown.addProperty("user_id", "999");
    tracker.handle("VOICE_STATE_UPDATE", unknown);
    RegressionChecks.equal(null, tracker.getChannel().getUser("999"));
    VoiceUser before = tracker.getChannel().getUser("123");
    RegressionChecks.equal("PrivateNick", before.getName());
    RegressionChecks.equal(true, before.isSelfMuted());
    JsonObject speaking = new JsonObject(); speaking.addProperty("user_id", "123");
    tracker.handle("SPEAKING_START", speaking);
    long last = before.getLastSpokeAt();
    JsonObject partial = new JsonObject(); partial.addProperty("user_id", "123");
    tracker.handle("VOICE_STATE_UPDATE", partial);
    RegressionChecks.equal(before, tracker.getChannel().getUser("123"));
    JsonObject update = account("123", "NewName", "NewUser", "NewAvatar");
    update.add("nick", JsonNull.INSTANCE);
    tracker.handle("VOICE_STATE_UPDATE", update);
    VoiceUser after = tracker.getChannel().getUser("123");
    RegressionChecks.equal("NewName", after.getName());
    RegressionChecks.equal("NewAvatar", after.getAvatar());
    RegressionChecks.equal("NewUser", after.getUsername());
    RegressionChecks.equal(true, after.isSpeaking() && after.isSelfMuted());
    RegressionChecks.equal(last, after.getLastSpokeAt());
    RegressionChecks.equal(0, events.size());
    RegressionChecks.equal(true, HeadResolver.resolve(after, MinecraftLinks.parse("")).url().contains("NewAvatar"));
    JsonObject removeAvatar = new JsonObject(); removeAvatar.addProperty("id", "123"); removeAvatar.add("avatar", JsonNull.INSTANCE);
    JsonObject event = new JsonObject(); event.add("user", removeAvatar);
    tracker.handle("VOICE_STATE_UPDATE", event);
    RegressionChecks.equal(null, tracker.getChannel().getUser("123").getAvatar());
    RegressionChecks.equal("NewName", tracker.getChannel().getUser("123").getName());
    JsonObject unmute = new JsonObject(); unmute.addProperty("user_id", "123");
    JsonObject newState = new JsonObject(); newState.addProperty("self_mute", false); unmute.add("voice_state", newState);
    tracker.handle("VOICE_STATE_UPDATE", unmute);
    RegressionChecks.equal(VoiceEventType.UNMUTE, events.getFirst().type());
    tracker.handle("SPEAKING_STOP", speaking);
    RegressionChecks.equal(false, tracker.getChannel().getUser("123").isSpeaking());
    tracker.handle("VOICE_STATE_DELETE", speaking);
    RegressionChecks.equal(null, tracker.getChannel().getUser("123"));
    RegressionChecks.equal(VoiceEventType.LEAVE, events.getLast().type());
    tracker.detach();
    RegressionChecks.equal(null, tracker.getChannel());
    RegressionChecks.equal(false, log.messages.toString().contains("Private"));
    RegressionChecks.equal(false, log.messages.toString().contains("NewName"));
    checkCancellation(log);
    System.out.println("Voice tracker and IPC cancellation checks passed.");
  }

  private static JsonObject account(String id, String global, String username, String avatar) {
    JsonObject user = new JsonObject(); user.addProperty("id", id); user.addProperty("global_name", global);
    user.addProperty("username", username); user.addProperty("avatar", avatar);
    JsonObject entry = new JsonObject(); entry.add("user", user); return entry;
  }

  private static void checkCancellation(RecordingLogger log) throws Exception {
    CountDownLatch closed = new CountDownLatch(1), sent = new CountDownLatch(1);
    IpcTransport transport = new IpcTransport() {
      @Override public void readFully(byte[] data) throws IOException {
        try { closed.await(); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
        throw new IOException("PrivateLocalPath");
      }
      @Override public void write(byte[] data) { sent.countDown(); }
      @Override public void close() { closed.countDown(); }
    };
    RpcConnection connection = new RpcConnection(transport, log, (name, data) -> {});
    ExecutorService worker = Executors.newSingleThreadExecutor();
    try {
      connection.start();
      var pending = worker.submit(() -> connection.request("TEST", null));
      RegressionChecks.equal(true, sent.await(3, TimeUnit.SECONDS));
      connection.close();
      boolean cancelled = false;
      try { pending.get(3, TimeUnit.SECONDS); }
      catch (ExecutionException ex) { cancelled = ex.getCause() instanceof IOException; }
      RegressionChecks.equal(true, cancelled);
      worker.submit(() -> { connection.awaitClosed(); return null; }).get(3, TimeUnit.SECONDS);
      RegressionChecks.equal(false, log.messages.toString().contains("PrivateLocalPath"));
    } finally { connection.close(); worker.shutdownNow(); }
  }

  private static final class RecordingLogger implements DiscordLogger {
    private final List<String> messages = java.util.Collections.synchronizedList(new ArrayList<>());
    public void info(String message) { messages.add(message); }
    public void warn(String message) { messages.add(message); }
    public void debug(String message) { messages.add(message); }
    public void error(String message, Throwable ex) { messages.add(message); }
  }
}
