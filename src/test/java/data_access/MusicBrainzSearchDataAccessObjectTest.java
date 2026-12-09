package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Song;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import use_case.search.SearchDataAccessInterface;
import use_case.search.SearchException;
import use_case.search.SearchMode;

/** Tests recording conversion and query construction with controlled HTTP responses. */
class MusicBrainzSearchDataAccessObjectTest {
  private static final String FIRST_ID = "11111111-1111-4111-8111-111111111111";
  private static final String SECOND_ID = "22222222-2222-4222-8222-222222222222";
  private static final String RELEASE_ID = "33333333-3333-4333-8333-333333333333";

  @Test
  void convertsRecordingToSong() throws SearchException {
    final JSONObject firstCredit = new JSONObject().put("name", "Artist A")
        .put("joinphrase", " feat. ");
    final JSONObject secondCredit = new JSONObject()
        .put("artist", new JSONObject().put("name", "Artist B"));
    final JSONObject release = new JSONObject().put("id", RELEASE_ID).put("title", "Album");
    final JSONObject recording = recording(FIRST_ID, "Song")
        .put("length", 184500)
        .put("first-release-date", "2016-08-20")
        .put("artist-credit", new JSONArray().put(firstCredit).put(secondCredit))
        .put("releases", new JSONArray().put(release));

    final List<Song> songs = daoReturning(new JSONArray().put(recording)).searchSongs("Song");
    assertEquals(1, songs.size());
    final Song song = songs.get(0);
    assertEquals("musicbrainz:" + FIRST_ID, song.getId());
    assertEquals("Song", song.getTitle());
    assertEquals("Artist A feat. Artist B", song.getArtist());
    assertEquals("Album", song.getAlbum());
    assertEquals("2016", song.getReleaseYear());
    assertEquals(184, song.getDurationSeconds());
    assertEquals(URI.create("https://coverartarchive.org/release/" + RELEASE_ID + "/front-250"),
        song.getArtwork());
  }

  @Test
  void handlesMissingOptionalMetadata() throws SearchException {
    final JSONObject recording = recording(FIRST_ID, "Song").put("length", JSONObject.NULL);
    final Song song = daoReturning(new JSONArray().put(recording)).searchSongs("Song").get(0);
    assertEquals("Unknown artist", song.getArtist());
    assertEquals("Unknown album", song.getAlbum());
    assertEquals("", song.getReleaseYear());
    assertEquals(0, song.getDurationSeconds());
    assertNull(song.getArtwork());
  }

  @Test
  void keepsReleaseTitleWhenArtworkIdIsInvalid() throws SearchException {
    final JSONObject release = new JSONObject().put("id", "invalid/id").put("title", "Album");
    final JSONObject recording = recording(FIRST_ID, "Song").put("length", -1)
        .put("releases", new JSONArray().put(release));
    final Song song = daoReturning(new JSONArray().put(recording)).searchSongs("Song").get(0);
    assertEquals("Album", song.getAlbum());
    assertEquals(0, song.getDurationSeconds());
    assertNull(song.getArtwork());
  }

  @Test
  void skipsInvalidAndDuplicateRecordingsInSourceOrder() throws SearchException {
    final JSONArray recordings = new JSONArray()
        .put(JSONObject.NULL)
        .put(new JSONObject().put("title", "Missing ID"))
        .put(recording(FIRST_ID, "First"))
        .put(recording(FIRST_ID, "Duplicate"))
        .put(recording(SECOND_ID, "Second"));
    final List<Song> songs = daoReturning(recordings).searchSongs("Artist");
    assertEquals(2, songs.size());
    assertEquals("First", songs.get(0).getTitle());
    assertEquals("Second", songs.get(1).getTitle());
  }

  @Test
  void ranksQuarterlyChartMatchesAndKeepsSourceOrderForUnrankedTracks() throws SearchException {
    final JSONArray recordings = new JSONArray()
        .put(recording(FIRST_ID, "First"))
        .put(recording(RELEASE_ID, "Next"))
        .put(recording(SECOND_ID, "Charted"));
    final SearchDataAccessInterface dao = daoReturning(200,
        new JSONObject().put("recordings", recordings).toString(),
        Collections.singletonMap(SECOND_ID, 1200L));

    final List<Song> songs = dao.searchSongs("Artist");
    assertEquals("Charted", songs.get(0).getTitle());
    assertEquals("First", songs.get(1).getTitle());
    assertEquals("Next", songs.get(2).getTitle());
  }

  @Test
  void returnsEmptyListForNoMatches() throws SearchException {
    assertTrue(daoReturning(new JSONArray()).searchSongs("No matches").isEmpty());
  }

  @Test
  void reportsCompletelyInvalidRecordingResults() {
    final SearchDataAccessInterface dao = daoReturning(new JSONArray().put(new JSONObject()));
    assertThrows(SearchException.class, () -> dao.searchSongs("Song"));
  }

  @Test
  void reportsMissingRecordingsArray() {
    final SearchDataAccessInterface dao = daoReturning(200, "{}");
    assertThrows(SearchException.class, () -> dao.searchSongs("Song"));
  }

  @Test
  void reportsHttpFailure() {
    final SearchDataAccessInterface dao = daoReturning(503, "Unavailable");
    assertThrows(SearchException.class, () -> dao.searchSongs("Song"));
  }

  @Test
  void quotesSearchTextForBothFields() throws SearchException {
    final String query = "A\"B\"\\";
    final String phrase = "\"A\\\"B\\\"\\\\\"";
    assertSearchExpression(query, SearchMode.ALL, "recording:" + phrase + " OR artist:" + phrase);
  }

  @Test
  void matchesCombinedTitleAndArtistTermsInOneRequest() throws SearchException {
    assertSearchExpression("Pink + White Frank Ocean", SearchMode.ALL,
        "recording:\"Pink + White Frank Ocean\" OR artist:\"Pink + White Frank Ocean\""
            + " OR ((recording:\"Pink\" OR artist:\"Pink\")"
            + " AND (recording:\"White\" OR artist:\"White\")"
            + " AND (recording:\"Frank\" OR artist:\"Frank\")"
            + " AND (recording:\"Ocean\" OR artist:\"Ocean\"))");
  }

  @Test
  void restrictsSearchToArtistField() throws SearchException {
    assertSearchExpression("Frank Ocean", SearchMode.ARTIST, "artist:\"Frank Ocean\"");
  }

  @Test
  void restrictsSearchToRecordingField() throws SearchException {
    assertSearchExpression("Pink + White", SearchMode.TITLE, "recording:\"Pink + White\"");
  }

  @Test
  void linkedSearchKeepsOnlyRecordingsWithVideosVerifiedByYouTube() throws SearchException {
    final OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
      final okhttp3.HttpUrl url = chain.request().url();
      final JSONObject body;
      if (url.encodedPath().endsWith("/recording")) {
        body = new JSONObject().put("recordings", new JSONArray()
            .put(recording(FIRST_ID, "MusicBrainz only"))
            .put(recording(SECOND_ID, "MusicBrainz and YouTube")));
      } else {
        assertEquals("url-rels", url.queryParameter("inc"));
        final String stream = url.encodedPath().endsWith(SECOND_ID)
            ? "https://music.youtube.com/watch?v=M7lc1UVf-VE"
            : "https://www.youtube.com/watch?v=abcdefghijk";
        body = new JSONObject().put("relations", new JSONArray()
            .put(new JSONObject().put("type", "free streaming")
                .put("url", new JSONObject().put("resource", stream))));
      }
      return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
          .code(200).message("OK")
          .body(ResponseBody.create(body.toString(), MediaType.get("application/json"))).build();
    }).build();
    final OkHttpClient youtube = new OkHttpClient.Builder().addInterceptor(chain -> {
      assertEquals("/oembed", chain.request().url().encodedPath());
      final String video = chain.request().url().queryParameter("url");
      final boolean available = video.endsWith("M7lc1UVf-VE");
      return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
          .code(available ? 200 : 404).message("Test response")
          .body(ResponseBody.create("{\"type\":\"video\",\"html\":\"<iframe></iframe>\"}", null))
          .build();
    }).build();
    final MusicBrainzClient client = new MusicBrainzClient(http);
    final MusicBrainzSearchDataAccessObject dao =
        new MusicBrainzSearchDataAccessObject(client, Collections::emptyMap,
            new YouTubeVideoVerifier(youtube));
    final List<Song> matches = dao.searchYouTubeSongs("MusicBrainz", SearchMode.ALL);
    assertEquals(1, matches.size());
    assertEquals("musicbrainz:" + SECOND_ID, matches.get(0).getId());
  }

  @Test
  void retriesVideoVerificationWhenUnfilteredSearchReturnsTheSameRecording()
      throws SearchException {
    final AtomicInteger checks = new AtomicInteger();
    final MusicBrainzSearchDataAccessObject dao = linkedSongLookup(false, chain ->
        jsonResponse(chain, checks.getAndIncrement() == 0 ? 503 : 200,
            "{\"type\":\"video\",\"html\":\"<iframe></iframe>\"}"));

    final List<Song> matches = dao.searchYouTubeSongs("Ivy", SearchMode.TITLE);
    assertEquals(1, matches.size());
    assertEquals(2, checks.get());
  }

  @Test
  void findsOlderSavedSongWhenMusicBrainzRejectsTheVideoFilter() throws Exception {
    final MusicBrainzSearchDataAccessObject dao = linkedSongLookup(true, chain ->
        jsonResponse(chain, 200, "{\"type\":\"video\",\"html\":\"<iframe></iframe>\"}"));
    final Song song = new Song("saved-ivy", "Ivy", "Frank Ocean", "Blonde", 249, null);

    assertEquals(List.of("https://www.youtube.com/watch?v=M7lc1UVf-VE"),
        dao.lookupSongVideoLinks(song));
  }

  private MusicBrainzSearchDataAccessObject linkedSongLookup(boolean rejectFiltered,
      Interceptor verification) {
    final OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
      final okhttp3.HttpUrl url = chain.request().url();
      if (url.encodedPath().endsWith("/recording")) {
        if (rejectFiltered && url.queryParameter("query").contains("video:true")) {
          return jsonResponse(chain, 400, "{}");
        }
        final JSONObject ivy = recording(FIRST_ID, "Ivy").put("artist-credit", new JSONArray()
            .put(new JSONObject().put("name", "Frank Ocean")));
        return jsonResponse(chain, 200,
            new JSONObject().put("recordings", new JSONArray().put(ivy)).toString());
      }
      return jsonResponse(chain, 200, "{\"relations\":[{\"type\":\"free streaming\","
          + "\"url\":{\"resource\":\"https://www.youtube.com/watch?v=M7lc1UVf-VE\"}}]}");
    }).build();
    final long[] clock = {0};
    final MusicBrainzClient client = new MusicBrainzClient(http, () -> clock[0],
        nanos -> clock[0] += nanos);
    final OkHttpClient youtube = new OkHttpClient.Builder().addInterceptor(verification).build();
    return new MusicBrainzSearchDataAccessObject(client, Collections::emptyMap,
        new YouTubeVideoVerifier(youtube));
  }

  private Response jsonResponse(Interceptor.Chain chain, int status, String body) {
    return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
        .code(status).message("Test response")
        .body(ResponseBody.create(body, MediaType.get("application/json"))).build();
  }

  @Test
  void neverSubstitutesSampleSongsWhenMusicBrainzIsUnavailable() {
    final OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain ->
        new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
            .code(503).message("Service busy")
            .body(ResponseBody.create("{}", MediaType.get("application/json"))).build())
        .build();
    final long[] clock = {0};
    final MusicBrainzClient client = new MusicBrainzClient(http, () -> clock[0],
        nanos -> clock[0] += nanos);
    final MusicBrainzSearchDataAccessObject dao =
        new MusicBrainzSearchDataAccessObject(client, Collections::emptyMap);
    assertThrows(SearchException.class,
        () -> dao.searchYouTubeSongs("Her Way PARTYNEXTDOOR", SearchMode.ALL));
  }

  private void assertSearchExpression(String query, SearchMode mode, String expected)
      throws SearchException {
    final OkHttpClient httpClient = new OkHttpClient.Builder()
        .addInterceptor(chain -> {
          assertEquals(expected, chain.request().url().queryParameter("query"));
          return new Response.Builder()
              .request(chain.request())
              .protocol(Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .body(ResponseBody.create("{\"recordings\":[]}", MediaType.get("application/json")))
              .build();
        }).build();
    final SearchDataAccessInterface dao =
        new MusicBrainzSearchDataAccessObject(new MusicBrainzClient(httpClient));
    assertTrue(dao.searchSongs(query, mode).isEmpty());
  }

  private JSONObject recording(String id, String title) {
    return new JSONObject().put("id", id).put("title", title);
  }

  private SearchDataAccessInterface daoReturning(JSONArray recordings) {
    return daoReturning(200, new JSONObject().put("recordings", recordings).toString());
  }

  private SearchDataAccessInterface daoReturning(int status, String body) {
    return daoReturning(status, body, Collections.emptyMap());
  }

  private SearchDataAccessInterface daoReturning(int status, String body, Map<String, Long> listens) {
    final OkHttpClient httpClient = new OkHttpClient.Builder()
        .addInterceptor(chain -> new Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message("Test response")
            .body(ResponseBody.create(body, MediaType.get("application/json")))
            .build())
        .build();
    return new MusicBrainzSearchDataAccessObject(new MusicBrainzClient(httpClient), () -> listens);
  }
}
