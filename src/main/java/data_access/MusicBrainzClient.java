package data_access;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Retrieves JSON music metadata from the MusicBrainz web service. */
public final class MusicBrainzClient {
  private static final String SEARCH_URL = "https://musicbrainz.org/ws/2/recording";
  private static final String ARTIST_URL = "https://musicbrainz.org/ws/2/artist";
  private static final String RELEASE_URL = "https://musicbrainz.org/ws/2/release";
  private static final String RELEASE_GROUP_URL = "https://musicbrainz.org/ws/2/release-group";
  private static final String USER_AGENT =
      "Musify/1.0 (https://github.com/ryanjin333/Musify)";
  private static final int RESULT_LIMIT = 20;
  private static final int TIMEOUT_SECONDS = 12;
  private static final long REQUEST_INTERVAL = TimeUnit.SECONDS.toNanos(1);

  private static final Logger LOGGER = Logger.getLogger(MusicBrainzClient.class.getName());
  private static final long RETRY_DELAY = TimeUnit.SECONDS.toNanos(2);
  private static final long MAX_WAIT = TimeUnit.SECONDS.toNanos(5);
  private static final long SERVICE_COOLDOWN = TimeUnit.SECONDS.toNanos(10);
  private static final long SEARCH_CACHE_TTL = TimeUnit.MINUTES.toNanos(5);
  private static final int SEARCH_CACHE_SIZE = 64;

  private final OkHttpClient client;
  private final LongSupplier nanoTime;
  private final NanoSleeper sleeper;
  private final Map<HttpUrl, CachedSearch> searchCache = new LinkedHashMap<>(16, 0.75f, true);
  private long minimumInterval = REQUEST_INTERVAL;
  private boolean hasRequested;
  private long lastRequestFinished;

  /** Creates a client with bounded per-attempt request time and controlled retries. */
  public MusicBrainzClient() {
    this(new OkHttpClient.Builder()
        .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .build());
  }

  MusicBrainzClient(OkHttpClient client) {
    this(client, System::nanoTime, TimeUnit.NANOSECONDS::sleep);
  }

  MusicBrainzClient(OkHttpClient client, LongSupplier nanoTime, NanoSleeper sleeper) {
    this.client = client;
    this.nanoTime = nanoTime;
    this.sleeper = sleeper;
  }

  @FunctionalInterface
  interface NanoSleeper {
    void sleep(long nanos) throws InterruptedException;
  }

  /**
   * Searches for recordings using a MusicBrainz search expression.
   *
   * @param query the MusicBrainz search expression
   * @return the JSON response containing recording results
   * @throws IOException if the request fails or the response is invalid JSON
   */
  public JSONObject searchRecordings(String query) throws IOException {
    return search(SEARCH_URL, query, "recordings");
  }

  /**
   * Searches release editions with a MusicBrainz search expression.
   *
   * @param query release search expression
   * @return release search results
   * @throws IOException if retrieval fails
   */
  public JSONObject searchReleases(String query) throws IOException {
    return search(RELEASE_URL, query, "releases");
  }

  JSONObject searchReleaseGroups(String query) throws IOException {
    return search(RELEASE_GROUP_URL, query, "release-groups");
  }

  JSONObject searchArtists(String name) throws IOException {
    return search(ARTIST_URL, "artist:\"" + name.replace("\\", "\\\\")
        .replace("\"", "\\\"") + "\"", "artists");
  }

  /**
   * Retrieves a specific release with its ordered recordings and artist credits.
   *
   * @param releaseId MusicBrainz release identifier
   * @return release metadata including track lists
   * @throws IOException if retrieval fails or the identifier is invalid
   */
  public JSONObject lookupRelease(String releaseId) throws IOException {
    if (!MusicBrainzMetadata.isMusicBrainzId(releaseId)) {
      throw new IOException("Invalid MusicBrainz release identifier.");
    }
    final HttpUrl url = HttpUrl.get(RELEASE_URL).newBuilder()
        .addPathSegment(releaseId)
        .addQueryParameter("inc", "recordings+artist-credits")
        .addQueryParameter("fmt", "json")
        .build();
    return getJson(url);
  }

  /** Loads the active free-streaming links for a recording. */
  public synchronized List<String> lookupRecordingLinks(String recordingId) throws IOException {
    if (!MusicBrainzMetadata.isMusicBrainzId(recordingId)) {
      throw new IOException("Invalid MusicBrainz recording identifier.");
    }
    final HttpUrl url = HttpUrl.get(SEARCH_URL).newBuilder()
        .addPathSegment(recordingId)
        .addQueryParameter("inc", "url-rels")
        .addQueryParameter("fmt", "json")
        .build();
    final JSONArray relations = cachedJson(url, "relations").optJSONArray("relations");
    final List<String> links = new ArrayList<>();
    if (relations != null) {
      for (int index = 0; index < relations.length(); index++) {
        final JSONObject relation = relations.optJSONObject(index);
        if (relation != null && "free streaming".equals(relation.optString("type"))
            && !relation.optBoolean("ended")) {
          final JSONObject target = relation.optJSONObject("url");
          if (target != null) {
            links.add(target.optString("resource"));
          }
        }
      }
    }
    return links;
  }

  private synchronized JSONObject search(String endpoint, String query, String resultField)
      throws IOException {
    final HttpUrl url = HttpUrl.get(endpoint).newBuilder()
        .addEncodedQueryParameter("query", URLEncoder.encode(query, StandardCharsets.UTF_8.name()))
        .addQueryParameter("fmt", "json")
        .addQueryParameter("limit", String.valueOf(RESULT_LIMIT))
        .build();
    return cachedJson(url, resultField);
  }

  private JSONObject cachedJson(HttpUrl url, String resultField) throws IOException {
    final CachedSearch cached = searchCache.get(url);
    if (cached != null && nanoTime.getAsLong() - cached.savedAt < SEARCH_CACHE_TTL) {
      return new JSONObject(cached.json);
    }
    final JSONObject result = getJson(url);
    if (result.optJSONArray(resultField) != null) {
      searchCache.put(url, new CachedSearch(result.toString(), nanoTime.getAsLong()));
      if (searchCache.size() > SEARCH_CACHE_SIZE) {
        searchCache.remove(searchCache.keySet().iterator().next());
      }
    }
    return result;
  }

  private synchronized JSONObject getJson(HttpUrl url) throws IOException {
    final Request request = new Request.Builder()
        .url(url)
        .header("User-Agent", USER_AGENT)
        .header("Accept", "application/json")
        .build();
    for (int attempt = 1; ; attempt++) {
      waitForRequestSlot();
      final long started = nanoTime.getAsLong();
      try {
        return requestOnce(request);
      } catch (IOException exception) {
        final long delay = retryDelay(exception);
        if (delay > 0) {
          minimumInterval = delay;
        }
        final boolean retry = attempt == 1 && delay > 0 && delay <= MAX_WAIT
            && !Thread.currentThread().isInterrupted();
        if (attempt > 1 && exception instanceof HttpFailure
            && ((HttpFailure) exception).status == 503
            && !((HttpFailure) exception).searchShed) {
          minimumInterval = Math.max(minimumInterval, SERVICE_COOLDOWN);
        }
        LOGGER.log(Level.WARNING, "MusicBrainz {0}: attempt {1}, {2} ms, {3}; {4}",
            new Object[]{url.encodedPath(), attempt,
                TimeUnit.NANOSECONDS.toMillis(nanoTime.getAsLong() - started),
                failureDescription(exception), retry ? "retrying" : "giving up"});
        if (!retry) {
          throw exception;
        }
      }
    }
  }

  private JSONObject requestOnce(Request request) throws IOException {
    try (Response response = client.newCall(request).execute()) {
      if (!response.isSuccessful()) {
        throw new HttpFailure(response.code(), response.header("Retry-After"),
            "search-shed".equals(response.header("X-RateLimit-Who")));
      }
      final ResponseBody body = response.body();
      if (body == null) {
        throw new IOException("MusicBrainz returned an empty response.");
      }
      return new JSONObject(body.string());
    } catch (JSONException exception) {
      throw new IOException("MusicBrainz returned invalid JSON.", exception);
    } finally {
      lastRequestFinished = nanoTime.getAsLong();
      hasRequested = true;
      minimumInterval = REQUEST_INTERVAL;
    }
  }

  private static String failureDescription(IOException exception) {
    if (exception instanceof HttpFailure) {
      return exception.getMessage();
    }
    final Throwable cause = exception.getCause();
    return exception.getClass().getSimpleName()
        + (cause == null ? "" : " (" + cause.getClass().getSimpleName() + ")");
  }

  private static long retryDelay(IOException exception) {
    if (exception instanceof HttpFailure) {
      final HttpFailure failure = (HttpFailure) exception;
      switch (failure.status) {
        case 429:
        case 502:
        case 503:
        case 504:
          return Math.max(RETRY_DELAY, retryAfter(failure.retryAfter));
        default:
          return 0;
      }
    }
    final boolean callTimedOut = exception instanceof InterruptedIOException
        && "timeout".equalsIgnoreCase(exception.getMessage());
    return callTimedOut || exception instanceof SocketTimeoutException
        || exception instanceof SocketException
        || exception instanceof UnknownHostException ? RETRY_DELAY : 0;
  }

  private static long retryAfter(String value) {
    if (value == null) {
      return 0;
    }
    try {
      return TimeUnit.SECONDS.toNanos(Math.max(0, Long.parseLong(value.trim())));
    } catch (NumberFormatException exception) {
      try {
        final ZonedDateTime date = ZonedDateTime.parse(value.trim(),
            DateTimeFormatter.RFC_1123_DATE_TIME);
        final long millis = Duration.between(ZonedDateTime.now(), date).toMillis();
        return TimeUnit.MILLISECONDS.toNanos(Math.max(0, millis));
      } catch (DateTimeParseException | ArithmeticException invalid) {
        return 0;
      }
    }
  }

  private void waitForRequestSlot() throws IOException {
    if (Thread.currentThread().isInterrupted()) {
      throw new IOException("MusicBrainz request was interrupted.");
    }
    if (hasRequested) {
      final long remaining = minimumInterval - (nanoTime.getAsLong() - lastRequestFinished);
      if (remaining > 0 && minimumInterval > MAX_WAIT) {
        throw new IOException("MusicBrainz is cooling down after a service failure.");
      }
      if (remaining > 0) {
        try {
          sleeper.sleep(remaining);
        } catch (InterruptedException exception) {
          Thread.currentThread().interrupt();
          throw new IOException("MusicBrainz request was interrupted.", exception);
        }
      }
    }
  }

  private static final class CachedSearch {
    private final String json;
    private final long savedAt;

    CachedSearch(String json, long savedAt) {
      this.json = json;
      this.savedAt = savedAt;
    }
  }

  private static final class HttpFailure extends IOException {
    private final int status;
    private final String retryAfter;
    private final boolean searchShed;

    HttpFailure(int status, String retryAfter, boolean searchShed) {
      super("MusicBrainz returned HTTP " + status);
      this.status = status;
      this.retryAfter = retryAfter;
      this.searchShed = searchShed;
    }
  }
}
