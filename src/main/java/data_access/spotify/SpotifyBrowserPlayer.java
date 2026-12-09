package data_access.spotify;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import entity.Song;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;
import okhttp3.OkHttpClient;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import use_case.spotify.SpotifyPlayback;

/** Runs Spotify's official player in an isolated Chrome process and reports its actual state. */
public final class SpotifyBrowserPlayer implements SpotifyPlayback {
  private static final State STOPPED = new State("", 0, 0, false, 0, "");
  private final SpotifyApi api;
  private final SpotifySession session;
  private final SpotifyCatalog catalog;
  private volatile Browser browser;

  public SpotifyBrowserPlayer(SpotifySession session, SpotifyCatalog catalog, OkHttpClient http) {
    this.session = session;
    this.catalog = catalog;
    api = new SpotifyApi(session, http);
  }

  @Override
  public String play(Song song) throws IOException {
    session.accessToken();
    final String track = catalog.playbackUri(song);
    final Browser player = browser();
    final String device;
    try {
      device = player.device();
    } catch (IOException exception) {
      close();
      throw exception;
    }
    api.put(SpotifyApi.endpoint("me/player/play").addQueryParameter("device_id", device),
        new JSONObject().put("uris", new JSONArray().put(track)));
    return track;
  }

  @Override
  public void setPlaying(boolean playing) throws IOException {
    final Browser player = browser;
    if (player != null && !player.device.isEmpty()) {
      final String command = playing ? "play" : "pause";
      api.put(SpotifyApi.endpoint("me/player/" + command)
          .addQueryParameter("device_id", player.device), null);
    }
  }

  @Override
  public void seek(int seconds) throws IOException {
    final Browser player = browser;
    if (player != null && !player.device.isEmpty()) {
      api.put(SpotifyApi.endpoint("me/player/seek").addQueryParameter("device_id", player.device)
          .addQueryParameter("position_ms", Long.toString(Math.max(0, seconds) * 1000L)), null);
    }
  }

  @Override
  public State state() {
    final Browser player = browser;
    return player == null ? STOPPED : player.state;
  }

  @Override
  public synchronized void close() {
    final Browser player = browser;
    browser = null;
    if (player != null) {
      player.close();
    }
  }

  private synchronized Browser browser() throws IOException {
    final Browser existing = browser;
    if (existing != null && existing.process.isAlive() && !existing.ready.isCompletedExceptionally()) {
      return existing;
    }
    close();
    final Browser started = new Browser(chromePath());
    browser = started;
    return started;
  }

  private static Path chromePath() throws IOException {
    final String override = System.getenv("MUSIFY_CHROME_PATH");
    if (override != null && !override.isBlank() && Files.isExecutable(Path.of(override))) {
      return Path.of(override);
    }
    final String programFiles = System.getenv().getOrDefault("ProgramFiles", "C:/Program Files");
    final String localAppData = System.getenv().getOrDefault("LOCALAPPDATA", "C:/Chrome");
    for (String path : List.of("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
        "/usr/bin/google-chrome", "/usr/bin/google-chrome-stable",
        programFiles + "/Google/Chrome/Application/chrome.exe",
        localAppData + "/Google/Chrome/Application/chrome.exe")) {
      final Path candidate = Path.of(path);
      if (Files.isExecutable(candidate)) {
        return candidate;
      }
    }
    throw new IOException("Install Google Chrome or set MUSIFY_CHROME_PATH for Spotify playback.");
  }

  private final class Browser {
    private final CompletableFuture<String> ready = new CompletableFuture<>();
    private final HttpServer server;
    private final Path profile;
    private final Process process;
    private final String prefix = "/" + UUID.randomUUID() + "/";
    private final String origin;
    private volatile String device = "";
    private volatile State state = STOPPED;

    Browser(Path chrome) throws IOException {
      final byte[] page;
      try (InputStream stream = SpotifyBrowserPlayer.class.getResourceAsStream("/spotify/player.html")) {
        if (stream == null) {
          throw new IOException("Missing Spotify player page.");
        }
        page = stream.readAllBytes();
      }
      server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
      origin = "http://127.0.0.1:" + server.getAddress().getPort();
      server.createContext(prefix, exchange -> handle(exchange, page));
      Path chromeProfile = null;
      try {
        chromeProfile = Files.createTempDirectory("musify-spotify-");
        server.start();
        process = new ProcessBuilder(chrome.toString(), "--headless=new", "--no-first-run",
            "--no-default-browser-check", "--autoplay-policy=no-user-gesture-required",
            "--user-data-dir=" + chromeProfile, origin + prefix)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        profile = chromeProfile;
        process.onExit().thenRun(() -> {
          ready.completeExceptionally(new IOException("Spotify's Chrome player closed."));
          state = new State("", 0, 0, false, 0, "Spotify's Chrome player closed.");
        });
      } catch (IOException | RuntimeException exception) {
        server.stop(0);
        removeProfile(chromeProfile);
        throw exception;
      }
    }

    String device() throws IOException {
      if (!device.isEmpty()) {
        return device;
      }
      try {
        ready.get(22, TimeUnit.SECONDS);
        final String current = device;
        if (current.isEmpty()) {
          throw new IOException("Spotify's player lost its connection. Try again.");
        }
        return current;
      } catch (InterruptedException exception) {
        Thread.currentThread().interrupt();
        throw new IOException("Spotify playback was interrupted.", exception);
      } catch (ExecutionException exception) {
        throw new IOException(exception.getCause().getMessage(), exception);
      } catch (TimeoutException exception) {
        throw new IOException("Spotify's player did not connect in Chrome.", exception);
      }
    }

    private void handle(HttpExchange exchange, byte[] page) throws IOException {
      try {
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        final String path = exchange.getRequestURI().getPath();
        final String method = exchange.getRequestMethod();
        if (prefix.equals(path) && "GET".equals(method)) {
          respond(exchange, "text/html; charset=utf-8", page);
        } else if ((prefix + "token").equals(path) && "GET".equals(method)) {
          try {
            respond(exchange, "text/plain; charset=utf-8",
                session.accessToken().getBytes(StandardCharsets.UTF_8));
          } catch (IOException exception) {
            exchange.sendResponseHeaders(401, -1);
          }
        } else if ((prefix + "state").equals(path) && "POST".equals(method)
            && origin.equals(exchange.getRequestHeaders().getFirst("Origin"))) {
          updateState(new JSONObject(new String(exchange.getRequestBody().readNBytes(4096),
              StandardCharsets.UTF_8)));
          exchange.sendResponseHeaders(204, -1);
        } else {
          exchange.sendResponseHeaders(404, -1);
        }
      } catch (JSONException exception) {
        exchange.sendResponseHeaders(400, -1);
      } finally {
        exchange.close();
      }
    }

    private void updateState(JSONObject data) {
      device = data.optString("device");
      final String error = data.optString("error");
      state = new State(data.optString("track"), Math.max(0, data.optInt("position")) / 1000,
          Math.max(0, data.optInt("duration")) / 1000, data.optBoolean("playing"),
          data.optLong("finished"), error);
      if (!device.isEmpty()) {
        ready.complete(device);
      } else if (!error.isEmpty()) {
        ready.completeExceptionally(new IOException(error));
      }
    }

    private void close() {
      server.stop(0);
      process.destroy();
      try {
        if (!process.waitFor(2, TimeUnit.SECONDS)) {
          process.destroyForcibly();
        }
      } catch (InterruptedException exception) {
        process.destroyForcibly();
        Thread.currentThread().interrupt();
      }
      removeProfile(profile);
    }
  }

  private static void respond(HttpExchange exchange, String contentType, byte[] data)
      throws IOException {
    exchange.getResponseHeaders().set("Content-Type", contentType);
    exchange.sendResponseHeaders(200, data.length);
    exchange.getResponseBody().write(data);
  }

  private static void removeProfile(Path profile) {
    if (profile != null) {
      try (Stream<Path> children = Files.walk(profile)) {
        for (Path path : (Iterable<Path>) children.sorted(Comparator.reverseOrder())::iterator) {
          Files.deleteIfExists(path);
        }
      } catch (IOException ignored) {
        // The process may still hold a profile lock while closing.
      }
    }
  }
}
