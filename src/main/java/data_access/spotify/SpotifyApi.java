package data_access.spotify;

import java.io.IOException;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONException;
import org.json.JSONObject;

final class SpotifyApi {
  private static final HttpUrl BASE = HttpUrl.get("https://api.spotify.com/v1/");
  private static final MediaType JSON = MediaType.get("application/json");
  private final SpotifySession session;
  private final OkHttpClient http;

  SpotifyApi(SpotifySession session, OkHttpClient http) {
    this.session = session;
    this.http = http;
  }

  static HttpUrl.Builder endpoint(String path) {
    return BASE.newBuilder().addPathSegments(path);
  }

  JSONObject get(HttpUrl.Builder url) throws IOException {
    return request(new Request.Builder().url(url.build()));
  }

  void put(HttpUrl.Builder url, JSONObject body) throws IOException {
    final String content = body == null ? "" : body.toString();
    request(new Request.Builder().url(url.build()).put(RequestBody.create(content, JSON)));
  }

  private JSONObject request(Request.Builder request) throws IOException {
    for (int attempt = 0; attempt < 2; attempt++) {
      final String access = session.accessToken();
      try (Response response = http.newCall(request.header("Authorization", "Bearer " + access)
          .build()).execute()) {
        if (response.code() == 401 && attempt == 0) {
          session.invalidate(access);
          continue;
        }
        if (!response.isSuccessful()) {
          throw new IOException("Spotify returned HTTP " + response.code() + ".");
        }
        final String content = response.body() == null ? "" : response.body().string();
        return content.isEmpty() ? new JSONObject() : new JSONObject(content);
      } catch (JSONException exception) {
        throw new IOException("Spotify returned an invalid response.", exception);
      }
    }
    throw new IOException("Could not authenticate with Spotify.");
  }
}
