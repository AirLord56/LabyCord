package com.discordvoice.core.widget;

import com.discordvoice.core.DiscordVoice;
import com.discordvoice.core.voice.MinecraftLinkEntries;
import com.discordvoice.core.voice.MinecraftLinks;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Map;
import java.util.LinkedHashMap;
import net.labymod.api.Laby;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.gui.lss.property.annotation.AutoWidget;
import net.labymod.api.client.gui.screen.Parent;
import net.labymod.api.client.gui.screen.activity.Link;
import net.labymod.api.client.gui.screen.widget.Widget;
import net.labymod.api.client.gui.screen.widget.widgets.ComponentWidget;
import net.labymod.api.client.gui.screen.widget.widgets.input.ButtonWidget;
import net.labymod.api.client.gui.screen.widget.widgets.input.TextFieldWidget;
import net.labymod.api.client.gui.screen.widget.widgets.input.dropdown.DropdownWidget;
import net.labymod.api.client.gui.screen.widget.widgets.layout.list.HorizontalListWidget;
import net.labymod.api.client.gui.screen.widget.widgets.layout.list.VerticalListWidget;
import net.labymod.api.configuration.loader.property.ConfigProperty;
import net.labymod.api.configuration.settings.Setting;
import net.labymod.api.configuration.settings.SettingInfo;
import net.labymod.api.configuration.settings.accessor.SettingAccessor;
import net.labymod.api.configuration.settings.annotation.SettingElement;
import net.labymod.api.configuration.settings.annotation.SettingFactory;
import net.labymod.api.configuration.settings.annotation.SettingWidget;
import net.labymod.api.configuration.settings.widget.WidgetFactory;
import net.labymod.api.notification.Notification;

@AutoWidget
@SettingWidget
@Link("minecraft-link-manager-widget.lss")
public class MinecraftLinkManagerWidget extends VerticalListWidget<Widget> {
  private static final String PREFIX = "discordvoice.settings.manageMinecraftLinks.savedLinks.";
  private DropdownWidget<String> dropdown;
  private final Map<String, Entry> choices = new LinkedHashMap<>();
  private TextFieldWidget discordField;
  private TextFieldWidget nickField;
  private ButtonWidget save;
  private ButtonWidget remove;
  private Entry selected;

  @Override
  public void initialize(Parent parent) {
    super.initialize(parent);
    this.dropdown = new DropdownWidget<>();
    this.dropdown.addId("link-dropdown");
    this.addChild(this.dropdown);

    this.addChild(ComponentWidget.i18n(PREFIX + "discordHint"));
    this.discordField = new TextFieldWidget();
    this.discordField.maximalLength(32);
    this.discordField.setHoverComponent(Component.translatable(PREFIX + "discordHint"));
    this.discordField.addId("link-field");
    this.addChild(this.discordField);

    this.addChild(ComponentWidget.i18n(PREFIX + "minecraftHint"));
    this.nickField = new TextFieldWidget();
    this.nickField.maximalLength(16);
    this.nickField.setHoverComponent(Component.translatable(PREFIX + "minecraftHint"));
    this.nickField.addId("link-field");
    this.addChild(this.nickField);

    HorizontalListWidget actions = new HorizontalListWidget();
    actions.addId("link-actions");
    this.save = ButtonWidget.i18n(PREFIX + "save");
    this.save.setPressable(this::saveSelected);
    actions.addEntry(this.save);
    this.remove = ButtonWidget.i18n(PREFIX + "remove");
    this.remove.setPressable(this::removeSelected);
    actions.addEntry(this.remove);
    this.addChild(actions);
    this.dropdown.setChangeListener(label -> this.select(this.choices.get(label)));
    this.reload(null);
  }

  private ConfigProperty<String> links() {
    DiscordVoice addon = DiscordVoice.getInstance();
    return addon == null ? null : addon.configuration().minecraftLinks();
  }

  private void reload(String preferredKey) {
    ConfigProperty<String> links = this.links();
    this.choices.clear();
    this.dropdown.clear();
    Entry first = null;
    Entry preferred = null;
    if (links != null) {
      for (Map.Entry<String, String> link : MinecraftLinks.parse(links.get()).entries().entrySet()) {
        Entry entry = new Entry(link.getKey(), link.getValue());
        this.choices.put(entry.toString(), entry);
        this.dropdown.add(entry.toString());
        if (first == null) first = entry;
        if (entry.key().equals(preferredKey)) preferred = entry;
      }
    }
    Entry choice = preferred != null ? preferred : first;
    if (choice != null) {
      this.dropdown.setSelected(choice.toString(), false);
    } else {
      this.dropdown.add("—");
      this.dropdown.setSelected("—", false);
    }
    this.select(choice);
  }

  private void select(Entry entry) {
    this.selected = entry;
    boolean available = entry != null;
    this.discordField.setText(available ? entry.key() : "");
    this.nickField.setText(available ? entry.nick() : "");
    this.discordField.setEditable(available);
    this.nickField.setEditable(available);
    this.save.setEnabled(available);
    this.remove.setEnabled(available);
  }

  private void saveSelected() {
    Entry entry = this.selected;
    DiscordVoice addon = DiscordVoice.getInstance();
    if (entry == null || addon == null) return;
    String key = this.discordField.getText().strip();
    String nick = this.nickField.getText().strip();
    if (!MinecraftLinkEntries.validNick(nick)) {
      notifyUser("invalidNick");
      return;
    }
    // Existing legacy display-name keys may be kept, but new keys must be IDs/usernames.
    if (!MinecraftLinkEntries.validDiscordKey(key)
        && !MinecraftLinkEntries.normalize(key).equals(entry.key())) {
      notifyUser("invalidId");
      return;
    }
    ConfigProperty<String> links = addon.configuration().minecraftLinks();
    try {
      links.set(MinecraftLinkEntries.edit(links.get(), entry.key(), key, nick));
    } catch (IllegalArgumentException exception) {
      notifyUser(exception.getMessage());
      return;
    }
    addon.saveConfiguration();
    this.reload(MinecraftLinkEntries.normalize(key));
    notifyUser("saved");
  }

  private void removeSelected() {
    Entry entry = this.selected;
    DiscordVoice addon = DiscordVoice.getInstance();
    if (entry == null || addon == null) return;
    ConfigProperty<String> links = addon.configuration().minecraftLinks();
    if (!MinecraftLinkEntries.contains(links.get(), entry.key())) {
      this.reload(null);
      notifyUser("notFound");
      return;
    }
    links.set(MinecraftLinkEntries.remove(links.get(), entry.key()));
    addon.saveConfiguration();
    this.reload(null);
    notifyUser("removed");
  }

  private static void notifyUser(String message) {
    Laby.labyAPI().notificationController().push(Notification.builder()
        .title(Component.text("LabyCord"))
        .text(Component.translatable("discordvoice.settings.addMinecraftLink.messages." + message))
        .build());
  }

  private record Entry(String key, String nick) {
    @Override public String toString() { return this.key + " → " + this.nick; }
  }

  @SettingElement(extended = true)
  @Target(ElementType.FIELD)
  @Retention(RetentionPolicy.RUNTIME)
  public @interface ManagerSetting {}

  @SettingFactory
  public static class Factory implements WidgetFactory<ManagerSetting, MinecraftLinkManagerWidget> {
    @Override public Class<?>[] types() { return new Class<?>[]{String.class}; }
    @Override
    public MinecraftLinkManagerWidget[] create(Setting setting, ManagerSetting annotation,
        SettingInfo<?> info, SettingAccessor accessor) {
      return new MinecraftLinkManagerWidget[]{new MinecraftLinkManagerWidget()};
    }
  }
}
