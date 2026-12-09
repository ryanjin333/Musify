package data_access.spotify;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import okhttp3.FormBody;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONException;
import org.json.JSONObject;
import use_case.spotify.SpotifyConnection;

/** Owns the desktop PKCE flow and keeps Spotify credentials in memory. */
public final class SpotifySession implements SpotifyConnection {
  public static final String REDIRECT_URI = "http://127.0.0.1:8888/callback";
  private static final String SCOPES = "streaming user-read-private user-read-email "
      + "user-modify-playback-state user-top-read";
  private static final HttpUrl AUTHORIZE = HttpUrl.get("https://accounts.spotify.com/authorize");
  private static final String TOKEN_URL = "https://accounts.spotify.com/api/token";
  private static final SecureRandom RANDOM = new SecureRandom();
  private final OkHttpClient http;
  private final Clock clock;
  private final String redirectUri;
  private final Object refreshLock = new Object();
  private PendingLogin pending;
  private Token token;

  public SpotifySession(OkHttpClient http) {
    this(http, Clock.systemUTC(), System.getProperty("musify.spotify.redirectUri", REDIRECT_URI));
  }

  public SpotifySession(OkHttpClient http, String redirectUri) {
    this(http, Clock.systemUTC(), redirectUri);
  }

  SpotifySession(OkHttpClient http, Clock clock, String redirectUri) {
    this.http = http;
    this.clock = clock;
    this.redirectUri = redirectUri;
  }

  @Override
  public void connect(String clientId, Browser browser) throws IOException {
    if (clientId == null || !clientId.matches("[A-Za-z0-9]{32}")) {
      throw new IOException("Enter the Spotify Client ID from your developer dashboard.");
    }
    final URI redirect = loopbackRedirect(redirectUri);
    final PendingLogin login = new PendingLogin();
    synchronized (this) {
      if (pending != null) {
        throw new IOException("A Spotify connection is already in progress.");
      }
      pending = login;
    }
    try {
      final HttpServer callback = HttpServer.create(
          new InetSocketAddress(redirect.getHost(), redirect.getPort()), 0);
      try {
        callback.createContext(redirect.getPath(),
            exchange -> receive(exchange, login, redirect.getPath()));
        callback.start();
        browser.open(AUTHORIZE.newBuilder()
            .addQueryParameter("client_id", clientId).addQueryParameter("response_type", "code")
            .addQueryParameter("redirect_uri", redirectUri).addQueryParameter("scope", SCOPES)
            .addQueryParameter("state", login.state).addQueryParameter("code_challenge_method", "S256")
            .addQueryParameter("code_challenge", challenge(login.verifier)).build().uri());
        final String code = login.code.get(120, TimeUnit.SECONDS);
        final Token authorized = requestToken(clientId, new FormBody.Builder()
            .add("grant_type", "authorization_code").add("code", code)
            .add("redirect_uri", redirectUri).add("code_verifier", login.verifier), "");
        synchronized (this) {
          if (pending == login && !login.canceled) {
            token = authorized;
          }
        }
      } finally {
        callback.stop(0);
      }
    } catch (TimeoutException exception) {
      throw new IOException("Spotify sign-in timed out. Please try again.", exception);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new IOException("Spotify sign-in was interrupted.", exception);
    } catch (ExecutionException exception) {
      throw new IOException(exception.getCause().getMessage(), exception);
    } finally {
      synchronized (this) {
        if (pending == login) {
          pending = null;
        }
      }
    }
  }

  @Override
  public synchronized boolean isConnected() {
    return token != null;
  }

  @Override
  public synchronized void disconnect() {
    token = null;
    if (pending != null) {
      pending.canceled = true;
      pending.code.completeExceptionally(new IOException("Spotify sign-in was canceled."));
    }
  }

  public String accessToken() throws IOException {
    synchronized (refreshLock) {
      final Token current;
      synchronized (this) {
        current = token;
        if (current == null) {
          throw new IOException("Connect Spotify to use music search and playback.");
        }
        if (clock.millis() < current.expiresAt) {
          return current.access;
        }
      }
      final Token refreshed = requestToken(current.clientId,
          new FormBody.Builder().add("grant_type", "refresh_token")
              .add("refresh_token", current.refresh), current.refresh);
      synchronized (this) {
        if (token != current) {
          throw new IOException("The Spotify connection changed.");
        }
        token = refreshed;
        return refreshed.access;
      }
    }
  }

  synchronized void invalidate(String access) {
    if (token != null && token.access.equals(access)) {
      token.expiresAt = 0;
    }
  }

  private Token requestToken(String clientId, FormBody.Builder form, String previousRefresh)
      throws IOException {
    final Request request = new Request.Builder().url(TOKEN_URL)
        .post(form.add("client_id", clientId).build()).build();
    try (Response response = http.newCall(request).execute()) {
      if (!response.isSuccessful() || response.body() == null) {
        throw new IOException("Spotify sign-in failed (HTTP " + response.code() + ").");
      }
      final JSONObject json = new JSONObject(response.body().string());
      final long expires = Math.max(0, json.getLong("expires_in") - 30);
      return new Token(clientId, json.getString("access_token"),
          json.optString("refresh_token", previousRefresh), clock.millis() + expires * 1000);
    } catch (JSONException exception) {
      throw new IOException("Spotify returned an invalid sign-in response.", exception);
    }
  }

  private static URI loopbackRedirect(String configured) throws IOException {
    try {
      final URI uri = URI.create(configured);
      if ("http".equals(uri.getScheme()) && "127.0.0.1".equals(uri.getHost())
          && uri.getPort() > 0 && uri.getPort() <= 65535 && uri.getUserInfo() == null
          && uri.getQuery() == null && uri.getFragment() == null
          && uri.getRawPath().matches("/[A-Za-z0-9/_-]+")) {
        return uri;
      }
    } catch (IllegalArgumentException exception) {
      throw new IOException("The Spotify redirect URI is invalid.", exception);
    }
    throw new IOException("Use the registered Spotify redirect on 127.0.0.1 with a port and path.");
  }

  private static void receive(HttpExchange exchange, PendingLogin login, String path)
      throws IOException {
    try {
      final Map<String, String> query = queryParameters(exchange.getRequestURI().getRawQuery());
      final boolean matching = "GET".equals(exchange.getRequestMethod())
          && path.equals(exchange.getRequestURI().getPath())
          && login.state.equals(query.get("state"));
      final String code = query.get("code");
      final boolean success = matching && code != null && !code.isBlank();
      final byte[] message = (success ? "Spotify authorization received. Return to Musify."
          : "Spotify authorization was not completed. Return to Musify.")
          .getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
      exchange.getResponseHeaders().set("Cache-Control", "no-store");
      exchange.sendResponseHeaders(success ? 200 : 400, message.length);
      exchange.getResponseBody().write(message);
      if (success) {
        login.code.complete(code);
      } else if (matching) {
        login.code.completeExceptionally(new IOException("Spotify authorization was declined."));
      }
    } finally {
      exchange.close();
    }
  }

  private static Map<String, String> queryParameters(String query) {
    final Map<String, String> result = new HashMap<>();
    if (query != null) {
      for (String field : query.split("&")) {
        final int separator = field.indexOf('=');
        if (separator >= 0) {
          result.put(field.substring(0, separator),
              URLDecoder.decode(field.substring(separator + 1), StandardCharsets.UTF_8));
        }
      }
    }
    return result;
  }

  private static String challenge(String verifier) {
    try {
      return Base64.getUrlEncoder().withoutPadding().encodeToString(
          MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("Missing SHA-256 support.", exception);
    }
  }

  private static String randomValue() {
    final byte[] random = new byte[32];
    RANDOM.nextBytes(random);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(random);
  }

  private static final class PendingLogin {
    private final String state = randomValue();
    private final String verifier = randomValue();
    private final CompletableFuture<String> code = new CompletableFuture<>();
    private boolean canceled;
  }

  private static final class Token {
    private final String clientId;
    private final String access;
    private final String refresh;
    private long expiresAt;

    private Token(String clientId, String access, String refresh, long expiresAt) {
      this.clientId = clientId;
      this.access = access;
      this.refresh = refresh;
      this.expiresAt = expiresAt;
    }
  }
}
