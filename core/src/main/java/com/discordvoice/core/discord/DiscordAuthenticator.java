package com.discordvoice.core.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DiscordAuthenticator {

  public static final String DEFAULT_TOKEN_URL =
      "https://discord.com/api/oauth2/token";

  private static final List<String> SCOPES = List.of(
      "rpc",
      "rpc.voice.read",
      "rpc.voice.write",
      "identify"
  );

  private static final SecureRandom RANDOM = new SecureRandom();

  private static final String REDIRECT_URI = "http://localhost";

  private static final long DEFAULT_AUTHORIZE_TIMEOUT_SECONDS = 120L;
  private static final int HTTP_TIMEOUT_MILLIS = 10_000;

  private final DiscordCredentials credentials;
  private final DiscordLogger logger;
  private final String tokenUrl;
  private final long authorizeTimeoutSeconds;

  public DiscordAuthenticator(
      DiscordCredentials credentials,
      DiscordLogger logger,
      String tokenUrl
  ) {
    this(
        credentials,
        logger,
        tokenUrl,
        DEFAULT_AUTHORIZE_TIMEOUT_SECONDS
    );
  }

  public DiscordAuthenticator(
      DiscordCredentials credentials,
      DiscordLogger logger,
      String tokenUrl,
      long authorizeTimeoutSeconds
  ) {
    this.credentials = credentials;
    this.logger = logger;
    this.tokenUrl = tokenUrl;
    this.authorizeTimeoutSeconds = authorizeTimeoutSeconds;
  }

  public JsonObject authenticate(RpcConnection connection)
      throws IOException, InterruptedException {

    StoredToken token = this.credentials.loadToken();

    if (token != null) {
      JsonObject user =
          this.authenticateWithStoredToken(connection, token);

      if (user != null) {
        this.credentials.consumeAuthorizationPermission();
        return user;
      }
    }

    if (!this.credentials.consumeAuthorizationPermission()) {
      throw new DiscordException(
          -4,
          "Pulsa Conectar con Discord para autorizar tu cuenta."
      );
    }

    return this.authorize(connection);
  }


  private JsonObject authenticateWithStoredToken(
      RpcConnection connection,
      StoredToken token
  ) throws IOException, InterruptedException {

    try {
      if (token.isExpired()) {
        if (!token.canRefresh()) {
          return null;
        }

        this.logger.info(
            "Refreshing expired Discord authorization."
        );

        token = this.refresh(token);
      }

      return this.authenticateWithToken(
          connection,
          token.accessToken()
      );

    } catch (DiscordException exception) {
      this.logger.info(
          "Stored Discord authorization was rejected (code " + exception.getCode() + ")."
      );

      this.credentials.clearToken();
      return null;
    }
  }

  private JsonObject authorize(RpcConnection connection)
      throws IOException, InterruptedException {

    this.logger.info(
        "Waiting for Discord authorization."
    );

    byte[] random = new byte[32];
    RANDOM.nextBytes(random);

    String verifier = Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(random);

    String challenge = challenge(verifier);

    JsonArray scopes = new JsonArray();
    SCOPES.forEach(scopes::add);

    JsonObject args = new JsonObject();

    args.addProperty(
        "client_id",
        this.credentials.clientId().trim()
    );

    args.add("scopes", scopes);
    args.addProperty("code_challenge", challenge);
    args.addProperty("code_challenge_method", "S256");

    JsonElement response;

    try {
      response = connection.request(
          "AUTHORIZE",
          null,
          args,
          this.authorizeTimeoutSeconds
      );

    } catch (RpcTimeoutException exception) {
      throw new DiscordException(
          -2,
          "No se confirmó la autorización a tiempo. "
              + "Pulsa Conectar con Discord para reintentar."
      );
    }

    String code = response.isJsonObject()
        ? Json.string(response.getAsJsonObject(), "code")
        : null;

    if (code == null) {
      throw new DiscordException(
          -3,
          "Discord no devolvió el código de autorización"
      );
    }

    Map<String, String> parameters = new LinkedHashMap<>();

    parameters.put("grant_type", "authorization_code");
    parameters.put("code", code);
    parameters.put("code_verifier", verifier);
    parameters.put("redirect_uri", REDIRECT_URI);

    StoredToken token = this.requestToken(parameters);

    JsonObject user = this.authenticateWithToken(
        connection,
        token.accessToken()
    );

    if (user == null) {
      throw new DiscordException(
          -3,
          "Discord no devolvió el usuario autenticado"
      );
    }

    this.credentials.saveToken(token);

    return user;
  }

  private StoredToken refresh(StoredToken token)
      throws IOException {

    Map<String, String> parameters = new LinkedHashMap<>();

    parameters.put("grant_type", "refresh_token");
    parameters.put("refresh_token", token.refreshToken());

    StoredToken refreshed = this.requestToken(parameters);

    this.credentials.saveToken(refreshed);

    return refreshed;
  }

  private JsonObject authenticateWithToken(
      RpcConnection connection,
      String accessToken
  ) throws IOException, InterruptedException {

    JsonObject args = new JsonObject();

    args.addProperty("access_token", accessToken);

    JsonElement response =
        connection.request("AUTHENTICATE", args);

    return response.isJsonObject()
        ? Json.object(response.getAsJsonObject(), "user")
        : null;
  }

  private StoredToken requestToken(
      Map<String, String> parameters
  ) throws IOException {

    Map<String, String> form =
        new LinkedHashMap<>(parameters);

    form.put(
        "client_id",
        this.credentials.clientId().trim()
    );

    HttpURLConnection connection =
        (HttpURLConnection) URI.create(this.tokenUrl)
            .toURL()
            .openConnection();

    try {
      connection.setInstanceFollowRedirects(false);
      connection.setRequestMethod("POST");
      connection.setConnectTimeout(HTTP_TIMEOUT_MILLIS);
      connection.setReadTimeout(HTTP_TIMEOUT_MILLIS);
      connection.setDoOutput(true);

      connection.setRequestProperty(
          "Content-Type",
          "application/x-www-form-urlencoded"
      );

      connection.setRequestProperty(
          "User-Agent",
          "LabyCord (LabyMod addon)"
      );

      try (OutputStream output = connection.getOutputStream()) {
        output.write(
            encode(form).getBytes(StandardCharsets.UTF_8)
        );
      }

      int status = connection.getResponseCode();

      InputStream stream = status < 400
          ? connection.getInputStream()
          : connection.getErrorStream();

      String response = stream == null
          ? ""
          : readAll(stream);

      if (status != 200) {
        throw new DiscordException(
            status,
            "Discord rechazó la petición del token (HTTP "
                + status + ")"
        );
      }

      return this.parseToken(response);

    } finally {
      connection.disconnect();
    }
  }

  private StoredToken parseToken(String response)
      throws DiscordException {

    try {
      JsonObject json =
          JsonParser.parseString(response).getAsJsonObject();

      long expiresIn = json.get("expires_in").getAsLong();

      return new StoredToken(
          json.get("access_token").getAsString(),
          Json.string(json, "refresh_token"),
          System.currentTimeMillis() + expiresIn * 1000L
      );

    } catch (RuntimeException exception) {
      throw new DiscordException(
          -3,
          "Discord devolvió un token con formato no válido"
      );
    }
  }

  private static String challenge(String verifier) {

    try {
      byte[] digest = MessageDigest.getInstance("SHA-256")
          .digest(verifier.getBytes(StandardCharsets.US_ASCII));

      return Base64.getUrlEncoder()
          .withoutPadding()
          .encodeToString(digest);

    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException(
          "SHA-256 no disponible",
          exception
      );
    }
  }

  private static String encode(Map<String, String> form) {

    StringBuilder body = new StringBuilder();

    form.forEach((key, value) -> {

      if (body.length() > 0) {
        body.append('&');
      }

      body.append(
              URLEncoder.encode(key, StandardCharsets.UTF_8)
          )
          .append('=')
          .append(
              URLEncoder.encode(value, StandardCharsets.UTF_8)
          );
    });

    return body.toString();
  }

  private static String readAll(InputStream stream)
      throws IOException {

    try (
        InputStream input = stream;
        ByteArrayOutputStream output = new ByteArrayOutputStream()
    ) {
      input.transferTo(output);

      return output.toString(StandardCharsets.UTF_8);
    }
  }
}
