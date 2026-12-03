package com.discordvoice.core.hud;

import com.discordvoice.core.DiscordVoice;
import com.discordvoice.core.client.DiscordClient;
import com.discordvoice.core.hud.DiscordVoiceHudWidget.DiscordVoiceHudWidgetConfig;
import com.discordvoice.core.voice.HeadResolver;
import com.discordvoice.core.voice.HeadSource;
import com.discordvoice.core.voice.ListFitter;
import com.discordvoice.core.voice.MinecraftLinks;
import com.discordvoice.core.voice.NameFormatter;
import com.discordvoice.core.voice.StatusIcon;
import com.discordvoice.core.voice.VoiceChannel;
import com.discordvoice.core.voice.VoiceListSelector;
import com.discordvoice.core.voice.VoiceUser;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.labymod.api.Laby;
import net.labymod.api.client.session.Session;
import net.labymod.api.client.session.SessionAccessor;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.format.NamedTextColor;
import net.labymod.api.client.gfx.pipeline.renderer.text.TextRenderingOptions;
import net.labymod.api.client.gui.hud.hudwidget.HudWidgetConfig;
import net.labymod.api.client.gui.hud.hudwidget.SimpleHudWidget;
import net.labymod.api.client.gui.hud.position.HudSize;
import net.labymod.api.client.gui.screen.ScreenContext;
import net.labymod.api.client.gui.screen.widget.widgets.input.SliderWidget.SliderSetting;
import net.labymod.api.client.gui.screen.widget.widgets.input.SwitchWidget.SwitchSetting;
import net.labymod.api.client.render.font.RenderableComponent;
import net.labymod.api.configuration.loader.property.ConfigProperty;
import net.labymod.api.util.I18n;

public class DiscordVoiceHudWidget extends SimpleHudWidget<DiscordVoiceHudWidgetConfig> {

  private static final String KEY_PREFIX = "discordvoice.hudWidget.discordVoice.";

  private static final int FRAME_SIZE = 16;
  private static final int COMPACT_ICON_SIZE = 12;
  private static final int FRAME_STATUS_ICON_SIZE = 12;
  private static final int COMPACT_STATUS_ICON_SIZE = 10;
  private static final int SPRITE_SIZE = 16;
  private static final int PADDING = 2;
  private static final int NAME_GAP = 3;
  private static final int ICON_GAP = 4;
  private static final int ROW_SPACING = 2;
  private static final int HEAD_INSET = 2;

  // Each 16-pixel sprite has a 9-pixel glyph ending at pixel 12 and a 2-pixel gap.
  private static final int ICON_RIGHT_EDGE = 12;
  private static final int ICON_STEP = 11;
  private static final int ICON_WIDTH = 9;

  private final DiscordVoice addon;
  private final HeadIcons headIcons = new HeadIcons();
  private VoiceChannel exampleChannel;
  private String linksText = "";
  private MinecraftLinks links = MinecraftLinks.parse("");
  private String cachedOwnMinecraftName;
  private boolean cachedShowHeads = true;
  private boolean cachedShowDiscordAvatars = true;
  private final Map<VoiceUser, HeadSource> headSources = new LinkedHashMap<>(16, 0.75f, true) {
    @Override
    protected boolean removeEldestEntry(Map.Entry<VoiceUser, HeadSource> eldest) {
      return this.size() > 64;
    }
  };

  public DiscordVoiceHudWidget(DiscordVoice addon) {
    super("discordVoice", DiscordVoiceHudWidgetConfig.class);
    this.addon = addon;
  }

  @Override
  public void render(
      RenderPhase phase,
      ScreenContext screenContext,
      boolean isEditorContext,
      HudSize size
  ) {
    if (isEditorContext) {
      this.renderChannel(this.getExampleChannel(), phase, screenContext, size);
      return;
    }

    DiscordClient client = this.addon.getClient();
    if (client == null || !client.isConnected()) {
      this.renderMessage("notConnected", phase, screenContext, size);
      return;
    }

    VoiceChannel channel = client.getTracker().getChannel();
    if (channel == null) {
      this.renderMessage("noChannel", phase, screenContext, size);
      return;
    }

    this.renderChannel(channel, phase, screenContext, size);
  }

  @Override
  public boolean isVisibleInGame() {
    DiscordClient client = this.addon.getClient();
    if (client == null) {
      return false;
    }

    boolean hasChannel = client.isConnected() && client.getTracker().getChannel() != null;
    return hasChannel || Laby.references().chatAccessor().isChatOpen();
  }

  private void renderMessage(
      String key,
      RenderPhase phase,
      ScreenContext screenContext,
      HudSize size
  ) {
    Component message = Component.translatable(KEY_PREFIX + key).color(NamedTextColor.RED);
    RenderableComponent renderable = RenderableComponent.of(message);
    if (phase.canRender()) {
      screenContext.canvas().submitRenderableComponent(
          renderable,
          PADDING,
          PADDING,
          -1,
          TextRenderingOptions.SHADOW
      );
    }

    size.setWidth(PADDING * 2 + renderable.getWidth());
    size.setHeight(PADDING * 2 + renderable.getHeight());
  }

  private void renderChannel(
      VoiceChannel channel,
      RenderPhase phase,
      ScreenContext screenContext,
      HudSize size
  ) {
    DiscordVoiceHudWidgetConfig config = this.config;
    boolean frames = config.showFrames.get();
    boolean statusIcons = config.showStatusIcons.get();

    List<VoiceUser> allUsers = new ArrayList<>(channel.getUsers());
    float iconSize = frames ? FRAME_STATUS_ICON_SIZE : COMPACT_STATUS_ICON_SIZE;
    float rowHeight = frames ? FRAME_SIZE
        : (statusIcons ? COMPACT_ICON_SIZE : screenContext.canvas().getLineHeight());
    int limit = config.maxDisplayedUsers.get();
    if (config.fitToScreen.get()) {
      float lineHeight = screenContext.canvas().getLineHeight();
      limit = ListFitter.fit(
          allUsers.size(),
          limit,
          ScreenBounds.height(),
          PADDING * 2 + lineHeight + ROW_SPACING,
          rowHeight + ROW_SPACING,
          config.showHiddenCount.get() ? lineHeight + ROW_SPACING : 0
      );
    }

    List<VoiceUser> visible = VoiceListSelector.select(
        allUsers,
        limit,
        config.speakersFirst.get(),
        System.currentTimeMillis()
    );
    int hidden = allUsers.size() - visible.size();

    float nameX = PADDING + (frames ? FRAME_SIZE + NAME_GAP : 0);

    int maxNameLength = config.maxNameLength.get();
    RenderableComponent title = RenderableComponent.of(
        Component.text(NameFormatter.truncate(displayName(channel.getName(), "unknownChannel"), maxNameLength))
    );
    float width = PADDING * 2 + title.getWidth();
    float height = PADDING + title.getHeight() + ROW_SPACING;

    List<Row> rows = new ArrayList<>(visible.size());
    for (VoiceUser user : visible) {
      Component name = Component.text(NameFormatter.truncate(
          displayName(user.getName(), "unknownUser"), maxNameLength));
      if (!frames && user.isSpeaking()) {
        name = name.color(NamedTextColor.GREEN);
      }

      List<StatusIcon> icons = statusIcons ? StatusIcon.of(user) : List.of();
      Row row = new Row(user, RenderableComponent.of(name), icons);
      rows.add(row);

      float iconsWidth = icons.isEmpty() ? 0 : ICON_GAP + iconsWidth(icons.size(), iconSize);
      width = Math.max(width, nameX + row.name().getWidth() + iconsWidth + PADDING);
      height += rowHeight + ROW_SPACING;
    }

    RenderableComponent more = null;
    if (hidden > 0 && config.showHiddenCount.get()) {
      Component text = Component.text("+" + hidden + " ")
          .append(Component.translatable(KEY_PREFIX + "more"))
          .color(NamedTextColor.GRAY);
      more = RenderableComponent.of(text);
      width = Math.max(width, PADDING * 2 + more.getWidth());
      height += more.getHeight() + ROW_SPACING;
    }

    height += PADDING - ROW_SPACING;
    size.setWidth(width);
    size.setHeight(height);

    if (!phase.canRender()) {
      return;
    }

    if (config.showBackground.get()) {
      screenContext.canvas().submitIcon(HudSprite.BACKGROUND.icon(), 0, 0, width, height);
    }

    screenContext.canvas().submitRenderableComponent(
        title,
        PADDING,
        PADDING,
        -1,
        TextRenderingOptions.SHADOW
    );

    if (frames) {
      boolean showHeads = config.showHeads.get();
      boolean showDiscordAvatars = config.showDiscordAvatars.get();
      if (showHeads) {
        this.links();
      }
      String ownMinecraftName = showHeads && channel != this.exampleChannel
          ? this.getOwnMinecraftName() : null;
      if (this.cachedShowHeads != showHeads
          || this.cachedShowDiscordAvatars != showDiscordAvatars
          || !Objects.equals(this.cachedOwnMinecraftName, ownMinecraftName)) {
        this.cachedShowHeads = showHeads;
        this.cachedShowDiscordAvatars = showDiscordAvatars;
        this.cachedOwnMinecraftName = ownMinecraftName;
        this.headSources.clear();
      }
    }

    float y = PADDING + title.getHeight() + ROW_SPACING;
    for (Row row : rows) {
      this.renderRow(row, y, nameX, width, rowHeight, iconSize, screenContext);
      y += rowHeight + ROW_SPACING;
    }

    if (more != null) {
      screenContext.canvas().submitRenderableComponent(
          more,
          PADDING,
          y,
          -1,
          TextRenderingOptions.SHADOW
      );
    }
  }

  private void renderRow(
      Row row,
      float y,
      float nameX,
      float width,
      float rowHeight,
      float iconSize,
      ScreenContext screenContext
  ) {
    VoiceUser user = row.user();
    if (this.config.showFrames.get()) {
      HudSprite sprite = user.isSpeaking() ? HudSprite.FRAME_SPEAKING : HudSprite.FRAME;
      screenContext.canvas().submitIcon(sprite.icon(), PADDING, y, FRAME_SIZE, FRAME_SIZE);

      HeadSource head = this.getCachedHead(user);
      if (head.kind() == HeadSource.Kind.NONE) {
        RenderableComponent initial = RenderableComponent.of(Component.text(initialOf(user)));
        screenContext.canvas().submitRenderableComponent(
            initial,
            PADDING + (FRAME_SIZE - initial.getWidth()) / 2,
            y + (FRAME_SIZE - initial.getHeight()) / 2,
            -1,
            TextRenderingOptions.SHADOW
        );
      } else {
        screenContext.canvas().submitIcon(
            this.headIcons.get(head.url()),
            PADDING + HEAD_INSET,
            y + HEAD_INSET,
            FRAME_SIZE - HEAD_INSET * 2,
            FRAME_SIZE - HEAD_INSET * 2
        );
      }
    }

    screenContext.canvas().submitRenderableComponent(
        row.name(),
        nameX,
        y + (rowHeight - row.name().getHeight()) / 2,
        -1,
        TextRenderingOptions.SHADOW
    );

    this.renderStatusIcons(row.icons(), y + (rowHeight - iconSize) / 2, width, iconSize,
        screenContext);
  }

  /**
   * Aligns status icons to the right edge, preserving their list order.
   */
  private void renderStatusIcons(
      List<StatusIcon> icons,
      float y,
      float width,
      float iconSize,
      ScreenContext screenContext
  ) {
    float scale = iconSize / SPRITE_SIZE;
    float glyphsRight = width - PADDING;
    for (int index = 0; index < icons.size(); index++) {
      int fromRight = icons.size() - 1 - index;
      float x = glyphsRight - (ICON_RIGHT_EDGE + fromRight * ICON_STEP) * scale;
      screenContext.canvas().submitIcon(
          HudSprite.of(icons.get(index)).icon(),
          x,
          y,
          iconSize,
          iconSize
      );
    }
  }

  private MinecraftLinks links() {
    String text = this.addon.configuration().minecraftLinks().get();
    if (!Objects.equals(text, this.linksText)) {
      this.linksText = text;
      this.links = MinecraftLinks.parse(text);
      this.headSources.clear();
    }

    return this.links;
  }

  private HeadSource getCachedHead(VoiceUser user) {
    HeadSource source = this.headSources.get(user);
    if (source == null) {
      source = HeadResolver.resolve(user, this.links, this.cachedOwnMinecraftName,
          this.cachedShowHeads, this.cachedShowDiscordAvatars);
      this.headSources.put(user, source);
    }
    return source;
  }

  private String getOwnMinecraftName() {
    if (!this.addon.configuration().autoLinkOwnAccount().get()) {
      return null;
    }
    SessionAccessor accessor = Laby.labyAPI().minecraft().sessionAccessor();
    if (accessor == null) {
      return null;
    }
    Session session = accessor.getSession();
    return session == null ? null : session.getUsername();
  }

  private static float iconsWidth(int count, float iconSize) {
    return (count * ICON_STEP - (ICON_STEP - ICON_WIDTH)) * (iconSize / SPRITE_SIZE);
  }

  private static String displayName(String name, String key) {
    return name == null || name.isBlank() ? I18n.translate(KEY_PREFIX + key) : name;
  }

  private static String initialOf(VoiceUser user) {
    String name = user.getName();
    if (name == null || name.isEmpty()) {
      return "?";
    }

    return name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase();
  }

  private VoiceChannel getExampleChannel() {
    String channelName = I18n.translate(KEY_PREFIX + "preview.channel");
    String speakerName = I18n.translate(KEY_PREFIX + "preview.speaker");
    String mutedName = I18n.translate(KEY_PREFIX + "preview.muted");
    String deafenedName = I18n.translate(KEY_PREFIX + "preview.deafened");
    String serverMutedName = I18n.translate(KEY_PREFIX + "preview.serverMuted");

    VoiceChannel channel = this.exampleChannel;
    if (channel != null
        && channelName.equals(channel.getName())
        && speakerName.equals(channel.getUser("1").getName())
        && mutedName.equals(channel.getUser("2").getName())
        && deafenedName.equals(channel.getUser("3").getName())
        && serverMutedName.equals(channel.getUser("4").getName())) {
      return channel;
    }

    channel = new VoiceChannel("0", channelName);
    VoiceUser speaker = new VoiceUser("1", speakerName, null, false);
    speaker.setSpeaking(true);

    VoiceUser muted = new VoiceUser("2", mutedName, null, false);
    muted.setVoiceState(true, false, false, false);

    VoiceUser deafened = new VoiceUser("3", deafenedName, null, true);
    deafened.setVoiceState(true, true, false, false);

    VoiceUser serverMuted = new VoiceUser("4", serverMutedName, null, false);
    serverMuted.setVoiceState(false, false, true, false);

    channel.addUser(speaker);
    channel.addUser(muted);
    channel.addUser(deafened);
    channel.addUser(serverMuted);
    this.exampleChannel = channel;
    return channel;
  }

  private record Row(VoiceUser user, RenderableComponent name, List<StatusIcon> icons) {

  }

  public static class DiscordVoiceHudWidgetConfig extends HudWidgetConfig {

    @SwitchSetting
    private final ConfigProperty<Boolean> showBackground = new ConfigProperty<>(false);

    @SwitchSetting
    private final ConfigProperty<Boolean> showFrames = new ConfigProperty<>(true);

    @SwitchSetting
    private final ConfigProperty<Boolean> showHeads = new ConfigProperty<>(true);

    @SwitchSetting
    private final ConfigProperty<Boolean> showDiscordAvatars = new ConfigProperty<>(true);

    @SwitchSetting
    private final ConfigProperty<Boolean> showStatusIcons = new ConfigProperty<>(true);

    @SwitchSetting
    private final ConfigProperty<Boolean> speakersFirst = new ConfigProperty<>(true);

    @SwitchSetting
    private final ConfigProperty<Boolean> fitToScreen = new ConfigProperty<>(true);

    @SwitchSetting
    private final ConfigProperty<Boolean> showHiddenCount = new ConfigProperty<>(true);

    @SliderSetting(min = 1, max = 30)
    private final ConfigProperty<Integer> maxDisplayedUsers = new ConfigProperty<>(6);

    @SliderSetting(min = 8, max = 32)
    private final ConfigProperty<Integer> maxNameLength = new ConfigProperty<>(16);
  }
}
