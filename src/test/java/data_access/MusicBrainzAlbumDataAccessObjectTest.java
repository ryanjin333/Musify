package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Album;
import entity.Song;
import java.net.URI;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import use_case.album.AlbumDiscoveryException;

/** Tests release search and track mapping with deterministic HTTP responses. */
class MusicBrainzAlbumDataAccessObjectTest {
  private static final String RELEASE = "11111111-1111-4111-8111-111111111111";
  private static final String EDITION = "22222222-2222-4222-8222-222222222222";
  private static final String FIRST = "33333333-3333-4333-8333-333333333333";
  private static final String SECOND = "44444444-4444-4444-8444-444444444444";
  private static final URI ARTWORK = MusicBrainzMetadata.artworkForRelease(RELEASE);

  @Test
  void searchesAlbumReleasesWithEscapedTitleAndSharedHeaders() throws AlbumDiscoveryException {
    final JSONObject response = releases(new JSONArray().put(release(RELEASE, "Album")));
    final MusicBrainzAlbumDataAccessObject dao = returning(200, response.toString(), request -> {
      assertEquals("musicbrainz.org", request.url().host());
      assertEquals("/ws/2/release", request.url().encodedPath());
      assertEquals("release:\"A \\\"B\\\" \\\\ C\" AND primarytype:album AND artist:\"Artist\"",
          request.url().queryParameter("query"));
      assertEquals("json", request.url().queryParameter("fmt"));
      assertEquals("20", request.url().queryParameter("limit"));
      assertEquals("application/json", request.header("Accept"));
      assertEquals("Musify/1.0 (https://github.com/ryanjin333/Musify)",
          request.header("User-Agent"));
    });
    assertEquals(1, dao.searchAlbums("A \"B\" \\ C", "Artist").size());
  }

  @Test
  void restrictsReleaseSearchToOptionalArtist() throws AlbumDiscoveryException {
    final MusicBrainzAlbumDataAccessObject dao = returning(200, "{\"releases\":[]}", request ->
        assertEquals("release:\"Blonde\" AND primarytype:album AND artist:\"Frank Ocean\"",
            request.url().queryParameter("query")));
    assertTrue(dao.searchAlbums("Blonde", "Frank Ocean").isEmpty());
  }

  @Test
  void preservesDistinctEditionsAndOptionalCountryMetadata() throws AlbumDiscoveryException {
    final JSONObject first = release(RELEASE, "Album").put("date", "2016-08")
        .put("country", "XW").put("artist-credit", credits("Artist"));
    final JSONObject second = release(EDITION, "Album").put("country", "ZZZ")
        .put("date", JSONObject.NULL);
    final JSONArray entries = new JSONArray().put(JSONObject.NULL)
        .put(release("invalid", "Invalid")).put(first).put(first).put(second);
    final List<Album> albums = returning(releases(entries)).searchAlbums("Album", "Artist");
    assertEquals(2, albums.size());
    assertEquals(RELEASE, albums.get(0).getId());
    assertEquals("Album", albums.get(0).getTitle());
    assertEquals("Artist", albums.get(0).getArtist());
    assertEquals("2016-08", albums.get(0).getReleaseDate());
    assertEquals("XW", albums.get(0).getCountry());
    assertEquals(ARTWORK, albums.get(0).getArtwork());
    assertEquals(EDITION, albums.get(1).getId());
    assertEquals("ZZZ", albums.get(1).getCountry());
    assertEquals("", albums.get(1).getReleaseDate());
  }

  @Test
  void treatsMissingAndNonStringCountryAsUnknown() throws AlbumDiscoveryException {
    final JSONArray entries = new JSONArray()
        .put(release(RELEASE, "First").put("country", 123))
        .put(release(EDITION, "Second"));
    final List<Album> albums = returning(releases(entries)).searchAlbums("Album", "Artist");
    assertEquals("", albums.get(0).getCountry());
    assertEquals("", albums.get(1).getCountry());
    assertEquals("Unknown artist", albums.get(1).getArtist());
  }

  @Test
  void distinguishesEmptySearchFromInvalidResults() throws AlbumDiscoveryException {
    assertTrue(returning(releases(new JSONArray())).searchAlbums("No matches", "Artist").isEmpty());
    assertThrows(AlbumDiscoveryException.class, () ->
        returning(releases(new JSONArray().put(new JSONObject()))).searchAlbums("Album", "Artist"));
    assertThrows(AlbumDiscoveryException.class, () ->
        returning(new JSONObject()).searchAlbums("Album"));
  }

  @Test
  void ranksExactTitleMatchesByQuarterlyListensWithoutAnArtist() throws AlbumDiscoveryException {
    final JSONObject dylan = release(RELEASE, "Blonde on Blonde")
        .put("artist-credit", credits("Bob Dylan"))
        .put("releases", new JSONArray().put(release(RELEASE, "Blonde on Blonde")));
    final JSONObject other = release(EDITION, "Blonde")
        .put("artist-credit", credits("Another artist"))
        .put("releases", new JSONArray().put(release(EDITION, "Blonde")));
    final JSONObject ocean = release(FIRST, "Blonde")
        .put("artist-credit", credits("Frank Ocean"))
        .put("releases", new JSONArray()
            .put(release(FIRST, "Blond").put("status", "Official"))
            .put(release(SECOND, "Blonde").put("status", "Official")));
    final JSONObject body = new JSONObject().put("release-groups",
        new JSONArray().put(dylan).put(other).put(ocean));
    final Map<String, Long> listens = new HashMap<>();
    listens.put(RELEASE, 50_000L);
    listens.put(FIRST, 31_000L);
    final MusicBrainzAlbumDataAccessObject dao = returning(200, body.toString(), request -> {
      assertEquals("/ws/2/release-group", request.url().encodedPath());
      assertEquals("releasegroup:\"Blonde\" AND primarytype:album",
          request.url().queryParameter("query"));
    }, listens);
    final List<Album> albums = dao.searchAlbums("Blonde");
    assertEquals("Frank Ocean", albums.get(0).getArtist());
    assertEquals(SECOND, albums.get(0).getId());
    assertEquals("Another artist", albums.get(1).getArtist());
    assertEquals("Bob Dylan", albums.get(2).getArtist());
  }

  @Test
  void loadsSelectedEditionAndPreservesDiscOrderAndRepeatedRecordings()
      throws AlbumDiscoveryException {
    final JSONObject first = track(FIRST, "Recording title").put("title", "Edition title")
        .put("length", 184500).put("artist-credit", credits("Track artist"));
    final JSONObject second = track(SECOND, "Second");
    final JSONObject response = lookup(new JSONArray()
        .put(medium(new JSONArray().put(first).put(second)))
        .put(medium(new JSONArray().put(first))));
    final MusicBrainzAlbumDataAccessObject dao = returning(200, response.toString(), request -> {
      assertEquals("/ws/2/release/" + RELEASE, request.url().encodedPath());
      assertEquals("recordings+artist-credits", request.url().queryParameter("inc"));
      assertEquals("json", request.url().queryParameter("fmt"));
    });
    final List<Song> songs = dao.loadTracks(album());
    assertEquals(3, songs.size());
    assertEquals("musicbrainz:" + FIRST, songs.get(0).getId());
    assertEquals("Edition title", songs.get(0).getTitle());
    assertEquals("Track artist", songs.get(0).getArtist());
    assertEquals(184, songs.get(0).getDurationSeconds());
    assertEquals("Album", songs.get(0).getAlbum());
    assertEquals(ARTWORK, songs.get(0).getArtwork());
    assertEquals("musicbrainz:" + SECOND, songs.get(1).getId());
    assertEquals(songs.get(0).getId(), songs.get(2).getId());
  }

  @Test
  void fallsBackToRecordingMetadataAndSkipsInvalidTracks() throws AlbumDiscoveryException {
    final JSONObject valid = track(FIRST, "Recording title");
    valid.getJSONObject("recording").put("artist-credit", credits("Recording artist"))
        .put("length", 201000);
    final JSONArray tracks = new JSONArray().put(new JSONObject())
        .put(track("invalid", "Invalid")).put(valid);
    final List<Song> songs = returning(lookup(new JSONArray().put(medium(tracks))))
        .loadTracks(album());
    assertEquals(1, songs.size());
    assertEquals("Recording title", songs.get(0).getTitle());
    assertEquals("Recording artist", songs.get(0).getArtist());
    assertEquals(201, songs.get(0).getDurationSeconds());
  }

  @Test
  void handlesUnknownTrackDurationAndArtist() throws AlbumDiscoveryException {
    final JSONArray tracks = new JSONArray().put(track(FIRST, "Track"));
    final Song song = returning(lookup(new JSONArray().put(medium(tracks))))
        .loadTracks(album()).get(0);
    assertEquals(0, song.getDurationSeconds());
    assertEquals("Unknown artist", song.getArtist());
  }

  @Test
  void distinguishesEmptyTrackListFromMalformedLookup() throws AlbumDiscoveryException {
    assertTrue(returning(lookup(new JSONArray().put(medium(new JSONArray()))))
        .loadTracks(album()).isEmpty());
    assertThrows(AlbumDiscoveryException.class, () ->
        returning(lookup(new JSONArray().put(new JSONObject()))).loadTracks(album()));
    assertThrows(AlbumDiscoveryException.class, () -> returning(lookup(new JSONArray()
        .put(medium(new JSONArray().put(new JSONObject()))))).loadTracks(album()));
    assertThrows(AlbumDiscoveryException.class, () ->
        returning(lookup(new JSONArray()).put("id", EDITION)).loadTracks(album()));
  }

  @Test
  void rejectsInvalidReleaseIdentifierBeforeHttpRequest() {
    final MusicBrainzAlbumDataAccessObject dao = returning(200, "{}", request -> {
      throw new AssertionError("Invalid release identifier must not trigger HTTP");
    });
    final Album invalid = new Album("invalid/id", "Album", "Artist", "", "", null);
    assertThrows(AlbumDiscoveryException.class, () -> dao.loadTracks(invalid));
  }

  @Test
  void translatesHttpAndInvalidJsonFailures() {
    assertThrows(AlbumDiscoveryException.class, () ->
        returning(503, "Unavailable", request -> { }).searchAlbums("Album"));
    assertThrows(AlbumDiscoveryException.class, () ->
        returning(200, "not JSON", request -> { }).loadTracks(album()));
  }

  @Test
  void fallsBackToSimplerAlbumQueryAfterServiceShedsFilteredSearch() throws Exception {
    final JSONObject album = release(RELEASE, "Blonde")
        .put("primary-type", "Album")
        .put("artist-credit", credits("Frank Ocean"))
        .put("releases", new JSONArray().put(release(EDITION, "Blonde")));
    final JSONObject single = release(FIRST, "Blonde")
        .put("primary-type", "Single")
        .put("releases", new JSONArray().put(release(SECOND, "Blonde")));
    final JSONObject body = new JSONObject().put("release-groups",
        new JSONArray().put(album).put(single));
    final OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
      final String query = chain.request().url().queryParameter("query");
      final boolean shed = query.contains("primarytype");
      return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
          .code(shed ? 503 : 200).message("Test response").header("Retry-After", "1")
          .header("X-RateLimit-Who", "search-shed")
          .body(ResponseBody.create(body.toString(), MediaType.get("application/json"))).build();
    }).build();
    final long[] clock = {0};
    final MusicBrainzClient client = new MusicBrainzClient(http, () -> clock[0],
        nanos -> clock[0] += nanos);
    final MusicBrainzAlbumDataAccessObject dao =
        new MusicBrainzAlbumDataAccessObject(client, Collections::emptyMap);
    final List<Album> albums = dao.searchAlbums("Blonde");
    assertEquals(1, albums.size());
    assertEquals(EDITION, albums.get(0).getId());
  }

  @Test
  void findsBundledAlbumTracksDuringServiceOutage() throws Exception {
    final MusicBrainzAlbumDataAccessObject dao = returning(503, "Unavailable", request -> { });
    final List<Album> albums = dao.searchAlbums("Blonde", "Frank Ocean");
    assertEquals(1, albums.size());
    assertEquals("Frank Ocean", albums.get(0).getArtist());
    assertTrue(dao.loadTracks(albums.get(0)).stream()
        .anyMatch(song -> "Pink + White".equals(song.getTitle())));
  }

  @Test
  void findsBundledTracksWhenKnownRemoteAlbumCannotBeLoaded() throws Exception {
    final MusicBrainzAlbumDataAccessObject dao = returning(503, "Unavailable", request -> { });
    final Album blonde = new Album(EDITION, "Blonde", "Frank Ocean", "2016", "", null);
    assertTrue(dao.loadTracks(blonde).stream()
        .anyMatch(song -> "Pink + White".equals(song.getTitle())));
  }

  @Test
  void sharesRequestPacingAcrossSongSearchAndAlbumLookup() throws Exception {
    final long[] times = new long[2];
    final int[] calls = {0};
    final OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
      final int index = calls[0]++;
      times[index] = System.nanoTime();
      final String path = chain.request().url().encodedPath();
      assertEquals(index == 0 ? "/ws/2/recording" : "/ws/2/release/" + RELEASE, path);
      return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
          .code(200).message("OK")
          .body(ResponseBody.create("{}", MediaType.get("application/json"))).build();
    }).build();
    final MusicBrainzClient client = new MusicBrainzClient(http);
    client.searchRecordings("recording:\"Song\"");
    client.lookupRelease(RELEASE);
    assertEquals(2, calls[0]);
    assertTrue(times[1] - times[0] >= TimeUnit.SECONDS.toNanos(1));
  }

  private Album album() {
    return new Album(RELEASE, "Album", "Album artist", "2016", "XW", ARTWORK);
  }

  private JSONObject release(String id, String title) {
    return new JSONObject().put("id", id).put("title", title);
  }

  private JSONObject releases(JSONArray entries) {
    return new JSONObject().put("releases", entries);
  }

  private JSONObject lookup(JSONArray media) {
    return new JSONObject().put("id", RELEASE).put("media", media);
  }

  private JSONObject medium(JSONArray tracks) {
    return new JSONObject().put("tracks", tracks);
  }

  private JSONObject track(String id, String title) {
    return new JSONObject().put("recording", new JSONObject().put("id", id).put("title", title));
  }

  private JSONArray credits(String artist) {
    return new JSONArray().put(new JSONObject().put("name", artist));
  }

  private MusicBrainzAlbumDataAccessObject returning(JSONObject response) {
    return returning(200, response.toString(), request -> { });
  }

  private MusicBrainzAlbumDataAccessObject returning(int status, String body,
      Consumer<Request> inspect) {
    return returning(status, body, inspect, Collections.emptyMap());
  }

  private MusicBrainzAlbumDataAccessObject returning(int status, String body,
      Consumer<Request> inspect, Map<String, Long> listens) {
    final OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
      inspect.accept(chain.request());
      return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
          .code(status).message("Test response")
          .body(ResponseBody.create(body, MediaType.get("application/json"))).build();
    }).build();
    return new MusicBrainzAlbumDataAccessObject(new MusicBrainzClient(http), () -> listens);
  }
}
