package com.discordvoice.core.voice;

import com.discordvoice.core.discord.StoredToken;
import com.discordvoice.core.discord.WindowsTokenCipher;

/** Uses synthetic credentials to check the native Windows token protector. */
public final class WindowsTokenChecks {
  public static void main(String[] args) {
    StoredToken token = new StoredToken("test-access", "test-refresh", 123456789L);
    if (!WindowsTokenCipher.isSupported()) {
      boolean rejected = false;
      try { WindowsTokenCipher.protect("test-app", token); }
      catch (UnsupportedOperationException ex) { rejected = true; }
      RegressionChecks.equal(true, rejected);
      System.out.println("DPAPI unavailable on this OS; plaintext persistence is not supported.");
      return;
    }
    String encrypted = WindowsTokenCipher.protect("test-app", token);
    RegressionChecks.equal(true, encrypted.startsWith("dpapi-v1:"));
    RegressionChecks.equal(token, WindowsTokenCipher.unprotect("test-app", encrypted));
    boolean rejected = false;
    try { WindowsTokenCipher.unprotect("different-app", encrypted); }
    catch (RuntimeException ex) { rejected = true; }
    RegressionChecks.equal(true, rejected);
    rejected = false;
    try { WindowsTokenCipher.unprotect("test-app", "dpapi-v1:invalid!"); }
    catch (IllegalArgumentException ex) { rejected = true; }
    RegressionChecks.equal(true, rejected);
    System.out.println("Native Windows DPAPI checks passed.");
  }
}
