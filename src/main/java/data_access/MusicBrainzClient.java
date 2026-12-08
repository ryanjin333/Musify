package data_access;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONException;
import org.json.JSONObject;

/** Retrieves JSON music metadata from the MusicBrainz web service. */
public final class MusicBrainzClient {
  private static final String SEARCH_URL = "https://musicbrainz.org/ws/2/recording";
  private static final String RELEASE_URL = "https://musicbrainz.org/ws/2/release";
  private static final String USER_AGENT =
      "Musify/1.0 (https://github.com/ryanjin333/Musify)";
  private static final int RESULT_LIMIT = 20;
  private static final int TIMEOUT_SECONDS = 12;
  private static final long REQUEST_INTERVAL = TimeUnit.SECONDS.toNanos(1);

  private final OkHttpClient client;
  private boolean hasRequested;
  private long lastRequestFinished;

  /** Creates a client with bounded request time and no automatic connection retries. */
  public MusicBrainzClient() {
    this(new OkHttpClient.Builder()
        .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .build());
  }

  MusicBrainzClient(OkHttpClient client) {
    this.client = client;
  }

  /**
   * Searches for recordings using a MusicBrainz search expression.
   *
   * @param query the MusicBrainz search expression
   * @return the JSON response containing recording results
   * @throws IOException if the request fails or the response is invalid JSON
   */
  public JSONObject searchRecordings(String query) throws IOException {
    return search(SEARCH_URL, query);
  }

  /**
   * Searches release editions with a MusicBrainz search expression.
   *
   * @param query release search expression
   * @return release search results
   * @throws IOException if retrieval fails
   */
  public JSONObject searchReleases(String query) throws IOException {
    return search(RELEASE_URL, query);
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

  private JSONObject search(String endpoint, String query) throws IOException {
    final HttpUrl url = HttpUrl.get(endpoint).newBuilder()
        .addQueryParameter("query", query)
        .addQueryParameter("fmt", "json")
        .addQueryParameter("limit", String.valueOf(RESULT_LIMIT))
        .build();
    return getJson(url);
  }

  private synchronized JSONObject getJson(HttpUrl url) throws IOException {
    waitForRequestSlot();
    final Request request = new Request.Builder()
        .url(url)
        .header("User-Agent", USER_AGENT)
        .header("Accept", "application/json")
        .build();

    try (Response response = client.newCall(request).execute()) {
      if (!response.isSuccessful()) {
        throw new IOException("MusicBrainz returned HTTP " + response.code());
      }
      final ResponseBody body = response.body();
      if (body == null) {
        throw new IOException("MusicBrainz returned an empty response.");
      }
      return new JSONObject(body.string());
    } catch (JSONException exception) {
      throw new IOException("MusicBrainz returned invalid JSON.", exception);
    } finally {
      lastRequestFinished = System.nanoTime();
      hasRequested = true;
    }
  }

  private void waitForRequestSlot() throws IOException {
    if (hasRequested) {
      final long remaining = REQUEST_INTERVAL - (System.nanoTime() - lastRequestFinished);
      if (remaining > 0) {
        try {
          TimeUnit.NANOSECONDS.sleep(remaining);
        } catch (InterruptedException exception) {
          Thread.currentThread().interrupt();
          throw new IOException("MusicBrainz request was interrupted.", exception);
        }
      }
    }
  }
}
