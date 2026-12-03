package com.discordvoice.core.voice;

/**
 * Fits voice rows within the available screen height.
 */
public final class ListFitter {

  private ListFitter() {
  }

  /**
   * Returns the visible row limit, from 1 to {@code configured}.
   *
   * @param fixedHeight height of the fixed padding and title
   * @param moreHeight height of the hidden-user count, or zero when disabled
   */
  public static int fit(
      int users,
      int configured,
      float available,
      float fixedHeight,
      float rowHeight,
      float moreHeight
  ) {
    int rows = Math.max(Math.min(configured, users), 1);
    while (rows > 1) {
      float reserved = users > rows ? moreHeight : 0;
      if (fitsRows(rows, available, fixedHeight + reserved, rowHeight)) {
        break;
      }

      rows--;
    }

    return rows;
  }

  private static boolean fitsRows(int rows, float available, float fixedHeight, float rowHeight) {
    return fixedHeight + rows * rowHeight <= available;
  }
}
