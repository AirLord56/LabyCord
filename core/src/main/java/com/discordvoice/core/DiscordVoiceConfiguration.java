package com.discordvoice.core;

import net.labymod.api.addon.AddonConfig;
import net.labymod.api.client.gui.screen.key.Key;
import net.labymod.api.client.gui.screen.widget.widgets.input.KeybindWidget.KeyBindSetting;
import net.labymod.api.client.gui.screen.widget.widgets.input.SwitchWidget.SwitchSetting;
import net.labymod.api.configuration.loader.annotation.ConfigName;
import net.labymod.api.configuration.loader.property.ConfigProperty;
import net.labymod.api.configuration.settings.annotation.SettingSection;
import com.discordvoice.core.widget.DiscordStatusWidget;
import net.labymod.api.client.gui.screen.widget.widgets.input.ButtonWidget.ButtonSetting;
import net.labymod.api.configuration.settings.Setting;
import net.labymod.api.util.MethodOrder;

@ConfigName("settings")
public class DiscordVoiceConfiguration extends AddonConfig {

  @SwitchSetting
  private final ConfigProperty<Boolean> enabled =
      new ConfigProperty<>(false);
  @SettingSection("authentication")
  @DiscordStatusWidget.StatusSetting
  private final ConfigProperty<String> discordStatus =
      new ConfigProperty<>("");

  @MethodOrder(after = "discordStatus")
  @ButtonSetting
  public void connectDiscord(Setting setting) {
    DiscordVoice addon = DiscordVoice.getInstance();

    if (addon != null) {
      addon.connectDiscord();
    }
  }

  @MethodOrder(after = "discordStatus")
  @ButtonSetting
  public void unlinkDiscord(Setting setting) {
    DiscordVoice addon = DiscordVoice.getInstance();

    if (addon != null) {
      addon.unlinkDiscord();
    }
  }


  @SettingSection("heads")
  private final MinecraftLinkConfig addMinecraftLink =
      new MinecraftLinkConfig();

  private final ManageMinecraftLinksConfig manageMinecraftLinks = new ManageMinecraftLinksConfig();

  @SwitchSetting
  private final ConfigProperty<Boolean> autoLinkOwnAccount =
      new ConfigProperty<>(true);

  private final ConfigProperty<String> minecraftLinks =
      new ConfigProperty<>("");

  @SettingSection("chat")
  @SwitchSetting
  private final ConfigProperty<Boolean> chatMessages =
      new ConfigProperty<>(false);

  @SwitchSetting
  private final ConfigProperty<Boolean> chatJoin =
      new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> chatLeave =
      new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> chatMute =
      new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> chatDeafen =
      new ConfigProperty<>(true);

  @SwitchSetting
  private final ConfigProperty<Boolean> chatOwnActions =
      new ConfigProperty<>(false);

  @SettingSection("hotkeys")
  @KeyBindSetting
  private final ConfigProperty<Key> muteKey =
      new ConfigProperty<>(Key.NONE);

  @KeyBindSetting
  private final ConfigProperty<Key> deafenKey =
      new ConfigProperty<>(Key.NONE);

  @SettingSection("debug")
  @SwitchSetting
  private final ConfigProperty<Boolean> debug =
      new ConfigProperty<>(false);

  // The encrypted token is the persistent format. Legacy fields support migration.
  private final ConfigProperty<String> encryptedToken =
      new ConfigProperty<>("");

  private final ConfigProperty<String> tokenClientId =
      new ConfigProperty<>("");

  private final ConfigProperty<String> accessToken =
      new ConfigProperty<>("");

  private final ConfigProperty<String> refreshToken =
      new ConfigProperty<>("");

  private final ConfigProperty<Long> tokenExpiresAt =
      new ConfigProperty<>(0L);

  @Override
  public ConfigProperty<Boolean> enabled() {
    return this.enabled;
  }

  public ConfigProperty<String> encryptedToken() {
    return this.encryptedToken;
  }

  public ConfigProperty<String> tokenClientId() {
    return this.tokenClientId;
  }

  public ConfigProperty<Boolean> autoLinkOwnAccount() {
    return this.autoLinkOwnAccount;
  }

  public ConfigProperty<String> minecraftLinks() {
    return this.minecraftLinks;
  }

  public ConfigProperty<Boolean> chatMessages() {
    return this.chatMessages;
  }

  public ConfigProperty<Boolean> chatJoin() {
    return this.chatJoin;
  }

  public ConfigProperty<Boolean> chatLeave() {
    return this.chatLeave;
  }

  public ConfigProperty<Boolean> chatMute() {
    return this.chatMute;
  }

  public ConfigProperty<Boolean> chatDeafen() {
    return this.chatDeafen;
  }

  public ConfigProperty<Boolean> chatOwnActions() {
    return this.chatOwnActions;
  }

  public ConfigProperty<Key> muteKey() {
    return this.muteKey;
  }

  public ConfigProperty<Key> deafenKey() {
    return this.deafenKey;
  }

  public ConfigProperty<Boolean> debug() {
    return this.debug;
  }

  public ConfigProperty<String> accessToken() {
    return this.accessToken;
  }

  public ConfigProperty<String> refreshToken() {
    return this.refreshToken;
  }

  public ConfigProperty<Long> tokenExpiresAt() {
    return this.tokenExpiresAt;
  }
}
