package com.discordvoice.core.discord;

import com.sun.jna.platform.win32.Crypt32Util;
import com.sun.jna.platform.win32.WinCrypt;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;

/**
 * Encrypts OAuth tokens with Windows DPAPI for the current OS user. JNA is required to
 * access the operating system's credential protection without embedding an encryption key.
 * If the native API is unavailable, the caller retains tokens only in memory.
 */
public final class WindowsTokenCipher {

  private static final String PREFIX = "dpapi-v1:";
  private static final int MAX_TOKEN_BYTES = 65536;
  private static final int MAX_ENCODED_LENGTH = 512 * 1024;

  private WindowsTokenCipher() {
  }

  public static boolean isSupported() {
    return System.getProperty("os.name", "")
        .toLowerCase(Locale.ROOT).startsWith("windows");
  }

  public static String protect(String clientId, StoredToken token) {
    requireWindows();
    if (token == null || token.accessToken() == null
        || token.accessToken().isBlank()) {
      throw new IllegalArgumentException("Missing access token");
    }

    byte[] access = token.accessToken().getBytes(StandardCharsets.UTF_8);
    byte[] refresh = (token.refreshToken() == null ? "" : token.refreshToken())
        .getBytes(StandardCharsets.UTF_8);
    byte[] plain = null;
    try {
      if (access.length > MAX_TOKEN_BYTES || refresh.length > MAX_TOKEN_BYTES) {
        throw new IllegalArgumentException("Invalid token size");
      }
      plain = ByteBuffer.allocate(Long.BYTES + 2 * Integer.BYTES
              + access.length + refresh.length)
          .putLong(token.expiresAt())
          .putInt(access.length).put(access)
          .putInt(refresh.length).put(refresh).array();

      byte[] protectedData = Crypt32Util.cryptProtectData(
          plain, entropy(clientId), WinCrypt.CRYPTPROTECT_UI_FORBIDDEN,
          "LabyCord OAuth2", null);
      return PREFIX + Base64.getEncoder().encodeToString(protectedData);
    } finally {
      Arrays.fill(access, (byte) 0);
      Arrays.fill(refresh, (byte) 0);
      if (plain != null) {
        Arrays.fill(plain, (byte) 0);
      }
    }
  }

  public static StoredToken unprotect(String clientId, String encoded) {
    requireWindows();
    if (encoded == null || !encoded.startsWith(PREFIX)
        || encoded.length() > MAX_ENCODED_LENGTH) {
      throw new IllegalArgumentException("Unsupported token format");
    }
    byte[] ciphertext = Base64.getDecoder().decode(encoded.substring(PREFIX.length()));
    byte[] plain = Crypt32Util.cryptUnprotectData(
        ciphertext, entropy(clientId), WinCrypt.CRYPTPROTECT_UI_FORBIDDEN, null);
    try {
      ByteBuffer input = ByteBuffer.wrap(plain);
      long expiresAt = input.getLong();
      String access = readString(input);
      String refresh = readString(input);
      if (access.isBlank() || input.hasRemaining()) {
        throw new IllegalArgumentException("Invalid token payload");
      }
      return new StoredToken(access, refresh, expiresAt);
    } finally {
      Arrays.fill(plain, (byte) 0);
    }
  }

  private static String readString(ByteBuffer input) {
    int length = input.getInt();
    if (length < 0 || length > MAX_TOKEN_BYTES || length > input.remaining()) {
      throw new IllegalArgumentException("Invalid token length");
    }
    byte[] bytes = new byte[length];
    try {
      input.get(bytes);
      return new String(bytes, StandardCharsets.UTF_8);
    } finally {
      Arrays.fill(bytes, (byte) 0);
    }
  }

  private static byte[] entropy(String clientId) {
    // Public application context, not an encryption key; DPAPI manages its own keys.
    return ("LabyCord:oauth2:v1:" + clientId).getBytes(StandardCharsets.UTF_8);
  }

  private static void requireWindows() {
    if (!isSupported()) {
      throw new UnsupportedOperationException("DPAPI is unavailable");
    }
  }
}
