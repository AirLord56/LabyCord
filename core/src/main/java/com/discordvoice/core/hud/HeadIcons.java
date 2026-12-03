package com.discordvoice.core.hud;

import java.util.LinkedHashMap;
import java.util.Map;
import net.labymod.api.client.gui.icon.Icon;

/**
 * Caches remote icons to avoid allocating them on every frame.
 */
public class HeadIcons {

  private static final int MAX_ENTRIES = 64;

  private final Map<String, Icon> icons = new LinkedHashMap<>(16, 0.75f, true) {
    @Override
    protected boolean removeEldestEntry(Map.Entry<String, Icon> eldest) {
      return this.size() > MAX_ENTRIES;
    }
  };

  public Icon get(String url) {
    return this.icons.computeIfAbsent(url, Icon::url);
  }
}
