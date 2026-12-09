package data_access.spotify;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Album;
import entity.Song;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.FormBody;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import use_case.search.SearchException;

class SpotifyCatalogIntegrationTest {
  private static final String CLIENT = "01234567890123456789012345678901";
  private static final String TRACK = "7eqoqGkKwgOaWNNHx90uEZ";
  private static final String ALBUM = "3mH6qwIy9crq0I9YQbOuDf";
  private static final String ARTWORK = "https://i.scdn.co/image/spotify-artwork";

  @Test
  void authorizesWithPkceAndRefreshesForSearchAndAlbumTracks() throws Exception {
    final String redirectUri;
    try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
      redirectUri = "http://127.0.0.1:" + socket.getLocalPort() + "/spotify/callback";
    }
    final AtomicReference<String> verifierHash = new AtomicReference<>();
    final AtomicInteger exchanges = new AtomicInteger();
    final AtomicInteger albumPages = new AtomicInteger();
    final OkHttpClient spotifyHttp = new OkHttpClient.Builder().addInterceptor(chain -> {
      final Request request = chain.request();
      final String path = request.url().encodedPath();
      if ("/api/token".equals(path)) {
        final FormBody form = (FormBody) request.body();
        assertEquals(CLIENT, field(form, "client_id"));
        assertEquals(null, field(form, "client_secret"));
        if (exchanges.getAndIncrement() == 0) {
          assertEquals("authorization_code", field(form, "grant_type"));
          assertEquals("real-test-code", field(form, "code"));
          assertEquals(redirectUri, field(form, "redirect_uri"));
          assertEquals(verifierHash.get(), digest(field(form, "code_verifier")));
          return reply(request, 200, new JSONObject().put("access_token", "first-test-token")
              .put("refresh_token", "test-refresh").put("expires_in", 3600));
        }
        assertEquals("refresh_token", field(form, "grant_type"));
        assertEquals("test-refresh", field(form, "refresh_token"));
        return reply(request, 200, new JSONObject().put("access_token", "fresh-test-token")
            .put("expires_in", 3600));
      }
      if ("Bearer first-test-token".equals(request.header("Authorization"))) {
        return reply(request, 401, new JSONObject());
      }
      assertEquals("Bearer fresh-test-token", request.header("Authorization"));
      if ("/v1/me/player/pause".equals(path)) {
        assertEquals("PUT", request.method());
        return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
            .code(200).message("OK").body(ResponseBody.create("OK", null)).build();
      }
      if ("/v1/search".equals(path)) {
        assertEquals("10", request.url().queryParameter("limit"));
        if ("album".equals(request.url().queryParameter("type"))) {
          return reply(request, 200, results("albums", album()));
        }
        assertEquals("Nights Frank Ocean", request.url().queryParameter("q"));
        return reply(request, 200, results("tracks", song().put("album", album())));
      }
      assertEquals("/v1/albums/" + ALBUM + "/tracks", path);
      final int page = albumPages.getAndIncrement();
      assertEquals(Integer.toString(page), request.url().queryParameter("offset"));
      return reply(request, 200, new JSONObject().put("items", new JSONArray().put(song()))
          .put("total", 2).put("next", page == 0 ? "next-page" : JSONObject.NULL));
    }).build();
    final SpotifySession session = new SpotifySession(spotifyHttp, redirectUri);
    final SpotifyCatalog catalog = new SpotifyCatalog(session, spotifyHttp);
    assertThrows(SearchException.class, () -> catalog.searchSongs("Nights Frank Ocean"));
    session.connect(CLIENT, uri -> {
      final HttpUrl authorization = HttpUrl.get(uri.toString());
      assertEquals("S256", authorization.queryParameter("code_challenge_method"));
      assertEquals(redirectUri, authorization.queryParameter("redirect_uri"));
      verifierHash.set(authorization.queryParameter("code_challenge"));
      assertEquals(400, callback(redirectUri, "unrelated-state", "wrong-code"));
      assertEquals(200, callback(redirectUri, authorization.queryParameter("state"), "real-test-code"));
    });
    assertTrue(session.isConnected());

    final Song result = catalog.searchSongs("Nights Frank Ocean").get(0);
    assertEquals("spotify:track:" + TRACK, result.getId());
    assertEquals("Frank Ocean", result.getArtist());
    assertEquals("Blonde", result.getAlbum());
    assertEquals(307, result.getDurationSeconds());
    assertEquals(URI.create(ARTWORK), result.getArtwork());
    assertEquals("2016", result.getReleaseYear());
    final Album album = catalog.searchAlbums("Blonde").get(0);
    final List<Song> tracks = catalog.loadTracks(album);
    assertEquals(2, tracks.size());
    assertEquals(2, albumPages.get());
    assertEquals(2, exchanges.get());
    assertEquals(URI.create(ARTWORK), tracks.get(0).getArtwork());
    new SpotifyApi(session, spotifyHttp).put(SpotifyApi.endpoint("me/player/pause"), null);

    session.disconnect();
    assertFalse(session.isConnected());
    assertThrows(SearchException.class, () -> catalog.searchSongs("Nights Frank Ocean"));
  }

  @Test
  void resolvesDemoTracksAlreadySavedByAnOlderBuild() throws IOException {
    final OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
      throw new AssertionError("Demo tracks should resolve locally.");
    }).build();
    final SpotifyCatalog catalog = new SpotifyCatalog(new SpotifySession(http), http);
    final Song demo = new Song("youtube:Fx3b85eDQvw", "Nights", "Frank Ocean", "Blonde",
        308, null);
    assertEquals("spotify:track:" + TRACK, catalog.playbackUri(demo));
  }

  private int callback(String redirectUri, String state, String code) throws IOException {
    final HttpRequest redirect = HttpRequest.newBuilder(URI.create(redirectUri
        + "?state=" + state + "&code=" + code)).timeout(Duration.ofSeconds(3)).build();
    try {
      return HttpClient.newHttpClient().send(redirect, HttpResponse.BodyHandlers.discarding())
          .statusCode();
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new IOException(exception);
    }
  }

  private static JSONObject results(String type, JSONObject item) {
    return new JSONObject().put(type, new JSONObject().put("items", new JSONArray().put(item)));
  }

  private static JSONObject album() {
    return new JSONObject().put("id", ALBUM).put("name", "Blonde")
        .put("release_date", "2016-08-20").put("artists", artists())
        .put("images", new JSONArray().put(new JSONObject().put("url", ARTWORK)));
  }

  private static JSONObject song() {
    return new JSONObject().put("id", TRACK).put("name", "Nights")
        .put("duration_ms", 307151).put("artists", artists());
  }

  private static JSONArray artists() {
    return new JSONArray().put(new JSONObject().put("name", "Frank Ocean"));
  }

  private static Response reply(Request request, int status, JSONObject json) {
    return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
        .code(status).message("Test response").body(ResponseBody.create(json.toString(), null))
        .build();
  }

  private static String field(FormBody form, String name) {
    for (int i = 0; i < form.size(); i++) {
      if (name.equals(form.name(i))) {
        return form.value(i);
      }
    }
    return null;
  }

  private static String digest(String value) {
    try {
      return Base64.getUrlEncoder().withoutPadding().encodeToString(
          MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII)));
    } catch (java.security.NoSuchAlgorithmException exception) {
      throw new AssertionError(exception);
    }
  }
}
