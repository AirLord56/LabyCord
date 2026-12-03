package com.discordvoice.core;

import com.discordvoice.core.voice.MinecraftLinkEntries;
import net.labymod.api.Laby;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.gui.screen.widget.widgets.input.ButtonWidget.ButtonSetting;
import net.labymod.api.client.gui.screen.widget.widgets.input.TextFieldWidget.TextFieldSetting;
import net.labymod.api.configuration.loader.Config;
import net.labymod.api.configuration.loader.property.ConfigProperty;
import net.labymod.api.configuration.settings.Setting;
import net.labymod.api.notification.Notification;
import net.labymod.api.util.MethodOrder;

public class MinecraftLinkConfig extends Config {

  private static final String PREFIX =
      "discordvoice.settings.addMinecraftLink.messages.";

  @TextFieldSetting(maxLength = 16)
  private final ConfigProperty<String> minecraftNick =
      new ConfigProperty<>("");

  @TextFieldSetting(maxLength = 32)
  private final ConfigProperty<String> discordId =
      new ConfigProperty<>("");

  @SuppressWarnings("unused")
  @MethodOrder(after = "discordId")
  @ButtonSetting
  public void saveLink(Setting setting) {

    DiscordVoice addon = DiscordVoice.getInstance();

    if (addon == null) {
      return;
    }

    String nick = this.minecraftNick.get().strip();
    String id = this.discordId.get().strip();

    if (!MinecraftLinkEntries.validNick(nick)) {
      notifyUser("invalidNick");
      return;
    }

    if (!MinecraftLinkEntries.validDiscordKey(id)) {
      notifyUser("invalidId");
      return;
    }

    ConfigProperty<String> links =
        addon.configuration().minecraftLinks();

    links.set(MinecraftLinkEntries.put(links.get(), id, nick));

    addon.saveConfiguration();

    notifyUser("saved");
  }

  @SuppressWarnings("unused")
  @MethodOrder(after = "discordId")
  @ButtonSetting
  public void removeLink(Setting setting) {

    DiscordVoice addon = DiscordVoice.getInstance();

    if (addon == null) {
      return;
    }

    String id = this.discordId.get().strip();

    if (!MinecraftLinkEntries.validDiscordKey(id)) {
      notifyUser("invalidId");
      return;
    }

    ConfigProperty<String> links =
        addon.configuration().minecraftLinks();

    if (!MinecraftLinkEntries.contains(links.get(), id)) {
      notifyUser("notFound");
      return;
    }

    links.set(MinecraftLinkEntries.remove(links.get(), id));

    addon.saveConfiguration();

    notifyUser("removed");
  }

  private static void notifyUser(String message) {

    Laby.labyAPI().notificationController().push(
        Notification.builder()
            .title(Component.text("LabyCord"))
            .text(Component.translatable(PREFIX + message))
            .build()
    );
  }
}
