package data_access;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONException;
import org.json.JSONObject;
import util.YouTubeLink;

final class YouTubeVideoVerifier {
  private static final HttpUrl OEMBED_URL = HttpUrl.get("https://www.youtube.com/oembed");
  private static final int MAX_CHECKS = 3;
  private final OkHttpClient client;

  YouTubeVideoVerifier() {
    this(new OkHttpClient.Builder().callTimeout(3, TimeUnit.SECONDS).build());
  }

  YouTubeVideoVerifier(OkHttpClient client) {
    this.client = client;
  }

  List<String> availableLinks(List<String> links) throws IOException {
    final Set<String> ids = new LinkedHashSet<>();
    for (String link : links) {
      final String id = YouTubeLink.videoId(link);
      if (id != null) {
        ids.add(id);
      }
      if (ids.size() == MAX_CHECKS) {
        break;
      }
    }
    final List<String> available = new ArrayList<>();
    IOException failure = null;
    for (String id : ids) {
      final String watch = "https://www.youtube.com/watch?v=" + id;
      try {
        if (isAvailable(watch)) {
          available.add(watch);
        }
      } catch (IOException exception) {
        if (Thread.currentThread().isInterrupted()) {
          throw exception;
        }
        failure = exception;
      }
    }
    if (available.isEmpty() && failure != null) {
      throw failure;
    }
    return available;
  }

  private boolean isAvailable(String watch) throws IOException {
    final HttpUrl url = OEMBED_URL.newBuilder().addQueryParameter("url", watch)
        .addQueryParameter("format", "json").build();
    final Request request = new Request.Builder().url(url).build();
    try (Response response = client.newCall(request).execute()) {
      final int status = response.code();
      if (status == 401 || status == 403 || status == 404 || status == 410) {
        return false;
      }
      final ResponseBody body = response.body();
      if (!response.isSuccessful() || body == null) {
        throw new IOException("YouTube video verification returned HTTP " + status + ".");
      }
      final JSONObject metadata = new JSONObject(body.string());
      return "video".equals(metadata.optString("type")) && !metadata.optString("html").isEmpty();
    } catch (JSONException exception) {
      throw new IOException("YouTube returned invalid video metadata.", exception);
    }
  }
}
