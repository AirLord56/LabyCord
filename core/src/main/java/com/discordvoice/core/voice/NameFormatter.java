package com.discordvoice.core.voice;

/**
 * Sanitizes and truncates participant and channel names.
 */
public final class NameFormatter {

  private static final String ELLIPSIS = "...";
  private static final int SECTION_SIGN = 0xA7;

  private NameFormatter() {
  }

  /**
   * Removes Minecraft formatting markers and control characters from external names.
   */
  public static String sanitize(String text) {
    if (text == null) {
      return null;
    }

    StringBuilder result = new StringBuilder(text.length());
    for (int offset = 0; offset < text.length();) {
      int codePoint = text.codePointAt(offset);
      if (codePoint != SECTION_SIGN && !Character.isISOControl(codePoint)) {
        result.appendCodePoint(codePoint);
      }
      offset += Character.charCount(codePoint);
    }
    return result.toString().strip();
  }

  /**
   * Truncates by Unicode code point, including the ellipsis in the length limit.
   */
  public static String truncate(String text, int maxLength) {
    if (text == null) {
      return "";
    }

    // UTF-16 length is an upper bound on the number of code points.
    if (text.length() <= maxLength) {
      return text;
    }

    int length = text.codePointCount(0, text.length());
    if (length <= maxLength) {
      return text;
    }

    int keep = Math.max(maxLength - ELLIPSIS.length(), 1);
    int end = text.offsetByCodePoints(0, keep);
    return text.substring(0, end).stripTrailing() + ELLIPSIS;
  }
}
