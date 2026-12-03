package com.discordvoice.core;

import com.discordvoice.core.widget.MinecraftLinkManagerWidget;
import net.labymod.api.configuration.loader.Config;
import net.labymod.api.configuration.loader.property.ConfigProperty;

public class ManageMinecraftLinksConfig extends Config {
  @MinecraftLinkManagerWidget.ManagerSetting
  private final ConfigProperty<String> savedLinks = new ConfigProperty<>("");
}
