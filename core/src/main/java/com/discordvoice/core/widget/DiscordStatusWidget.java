package com.discordvoice.core.widget;

import com.discordvoice.core.DiscordVoice;
import com.discordvoice.core.client.DiscordClient;
import com.discordvoice.core.client.ConnectionStatus;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import net.labymod.api.client.component.Component;
import net.labymod.api.client.component.format.NamedTextColor;
import net.labymod.api.client.gui.lss.property.annotation.AutoWidget;
import net.labymod.api.client.gui.screen.ScreenContext;
import net.labymod.api.client.gui.screen.activity.Link;
import net.labymod.api.client.gui.screen.widget.widgets.layout.list.HorizontalListWidget;
import net.labymod.api.client.render.font.RenderableComponent;
import net.labymod.api.client.gfx.pipeline.renderer.text.TextRenderingOptions;
import net.labymod.api.configuration.settings.Setting;
import net.labymod.api.configuration.settings.SettingInfo;
import net.labymod.api.configuration.settings.accessor.SettingAccessor;
import net.labymod.api.configuration.settings.annotation.SettingElement;
import net.labymod.api.configuration.settings.annotation.SettingFactory;
import net.labymod.api.configuration.settings.annotation.SettingWidget;
import net.labymod.api.configuration.settings.widget.WidgetFactory;

@AutoWidget
@SettingWidget
@Link("discord-status-widget.lss")
public class DiscordStatusWidget extends HorizontalListWidget {

  private static final String PREFIX =
      "discordvoice.settings.discordStatus.states.";

  private Component getStatus() {

    DiscordVoice addon = DiscordVoice.getInstance();

    if (addon == null || !addon.configuration().enabled().get()) {
      return Component.translatable(PREFIX + "disabled")
          .color(NamedTextColor.GRAY);
    }

    DiscordClient client = addon.getClient();

    if (client != null && client.isConnected()) {
      return Component.translatable(PREFIX + "connected")
          .color(NamedTextColor.GREEN);
    }

    if (client == null) {
      return Component.translatable(PREFIX + "disconnected").color(NamedTextColor.RED);
    }
    ConnectionStatus status = client.getStatus();
    return Component.translatable(PREFIX + status.key())
        .color(client.isRunning() ? NamedTextColor.GOLD : NamedTextColor.RED);
  }

  @Override
  public void renderWidget(ScreenContext context) {
    super.renderWidget(context);

    RenderableComponent text =
        RenderableComponent.of(this.getStatus());

    float x = this.bounds().getX() + 2;

    float y = this.bounds().getCenterY()
        - text.getHeight() / 2.0F;

    context.canvas().submitRenderableComponent(
        text,
        x,
        y,
        -1,
        TextRenderingOptions.SHADOW
    );
  }

  @SettingElement(extended = false)
  @Target(ElementType.FIELD)
  @Retention(RetentionPolicy.RUNTIME)
  public @interface StatusSetting {
  }

  @SettingFactory
  public static class Factory
      implements WidgetFactory<StatusSetting, DiscordStatusWidget> {

    @Override
    public Class<?>[] types() {
      return new Class<?>[]{String.class};
    }

    @Override
    public DiscordStatusWidget[] create(
        Setting setting,
        StatusSetting annotation,
        SettingInfo<?> info,
        SettingAccessor accessor
    ) {
      return new DiscordStatusWidget[]{
          new DiscordStatusWidget()
      };
    }
  }
}
