package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import entity.Playlist;
import entity.Song;
import interface_adapter.playlist.PlaylistPresenter;
import interface_adapter.playlist.PlaylistViewModel;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.playlist.PlaylistInteractor;
import use_case.search.SearchInputData;
import use_case.search.SearchInteractor;
import use_case.search.SearchOutputBoundary;
import use_case.search.SearchOutputData;

/** Connects the search backend to the existing playlist use case without live HTTP requests. */
class SearchBackendIntegrationTest {
  private static final String OWNER = "owner";
  private static final String RECORDING_ID = "11111111-1111-4111-8111-111111111111";
  private static final String RELEASE_ID = "22222222-2222-4222-8222-222222222222";

  @TempDir
  Path directory;

  @Test
  void searchesAndPersistsSongThroughPlaylistUseCase() {
    final SearchResult result = new SearchResult();
    searchReturning(200, recordingResponse(), result).execute(new SearchInputData("  Song  "));
    assertNull(result.error);
    assertNotNull(result.output);
    assertEquals("Song", result.output.getQuery());
    assertEquals(1, result.output.getSongs().size());
    final Song song = result.output.getSongs().get(0);
    assertEquals("musicbrainz:" + RECORDING_ID, song.getId());

    final FilePlaylistDataAccessObject storage = new FilePlaylistDataAccessObject(directory);
    final PlaylistViewModel model = new PlaylistViewModel();
    final PlaylistInteractor playlists =
        new PlaylistInteractor(storage, new PlaylistPresenter(model));
    playlists.create(OWNER, "Discovered music");
    final UUID selectedId = model.getSelectedId();
    assertNotNull(selectedId);
    playlists.addSong(OWNER, selectedId, song);
    assertNull(model.getError());
    assertEquals(selectedId, model.getSelectedId());

    final FilePlaylistDataAccessObject reopened = new FilePlaylistDataAccessObject(directory);
    final Playlist restored = findPlaylist(reopened, selectedId);
    assertEquals("Discovered music", restored.getName());
    assertEquals(1, restored.getTracks().size());
    final Song saved = restored.getTracks().get(0);
    assertEquals("musicbrainz:" + RECORDING_ID, saved.getId());
    assertEquals("Song", saved.getTitle());
    assertEquals("Artist", saved.getArtist());
    assertEquals("Album", saved.getAlbum());
    assertEquals(184, saved.getDurationSeconds());
    assertEquals(URI.create("https://coverartarchive.org/release/" + RELEASE_ID + "/front-250"),
        saved.getArtwork());

    // Adding the same external recording again must respect the existing duplicate rule.
    playlists.addSong(OWNER, selectedId, song);
    assertEquals("This song is already in the playlist.", model.getError());
    assertEquals(1, findPlaylist(reopened, selectedId).getTracks().size());
  }

  @Test
  void presentsEmptySearchAsSuccess() {
    final SearchResult result = new SearchResult();
    searchReturning(200, "{\"recordings\":[]}", result).execute(new SearchInputData("No matches"));
    assertNull(result.error);
    assertNotNull(result.output);
    assertEquals("No matches", result.output.getQuery());
    assertTrue(result.output.getSongs().isEmpty());
  }

  @Test
  void presentsHttpFailureAsSearchError() {
    final SearchResult result = new SearchResult();
    searchReturning(503, "Unavailable", result).execute(new SearchInputData("Song"));
    assertNull(result.output);
    assertEquals("Could not search for music. Please try again.", result.error);
  }

  @Test
  void presentsMalformedResponseAsSearchError() {
    final SearchResult result = new SearchResult();
    searchReturning(200, "{}", result).execute(new SearchInputData("Song"));
    assertNull(result.output);
    assertEquals("Could not search for music. Please try again.", result.error);
  }

  @Test
  void rejectsBlankSearchBeforeHttpRequest() {
    final SearchResult result = new SearchResult();
    final OkHttpClient httpClient = new OkHttpClient.Builder()
        .addInterceptor(chain -> fail("Blank searches must not send an HTTP request."))
        .build();
    final SearchInteractor search = new SearchInteractor(
        new MusicBrainzSearchDataAccessObject(new MusicBrainzClient(httpClient)), result);
    search.execute(new SearchInputData("   "));
    assertNull(result.output);
    assertEquals("Enter a song title or artist to search.", result.error);
  }

  private String recordingResponse() {
    final JSONObject artist = new JSONObject().put("name", "Artist");
    final JSONObject release = new JSONObject().put("id", RELEASE_ID).put("title", "Album");
    final JSONObject recording = new JSONObject().put("id", RECORDING_ID).put("title", "Song")
        .put("length", 184000)
        .put("artist-credit", new JSONArray().put(artist))
        .put("releases", new JSONArray().put(release));
    return new JSONObject().put("recordings", new JSONArray().put(recording)).toString();
  }

  private SearchInteractor searchReturning(int status, String body, SearchResult result) {
    final OkHttpClient httpClient = new OkHttpClient.Builder()
        .addInterceptor(chain -> new Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message("Test response")
            .body(ResponseBody.create(body, MediaType.get("application/json")))
            .build())
        .build();
    return new SearchInteractor(
        new MusicBrainzSearchDataAccessObject(new MusicBrainzClient(httpClient)), result);
  }

  private Playlist findPlaylist(FilePlaylistDataAccessObject storage, UUID id) {
    final List<Playlist> playlists = storage.findAll(OWNER);
    return playlists.stream().filter(playlist -> playlist.getId().equals(id)).findFirst()
        .orElseThrow(() -> new AssertionError("Expected playlist was not found"));
  }

  private static final class SearchResult implements SearchOutputBoundary {
    private SearchOutputData output;
    private String error;

    @Override
    public void prepareSuccessView(SearchOutputData outputData) {
      output = outputData;
      error = null;
    }

    @Override
    public void prepareFailView(String message) {
      output = null;
      error = message;
    }
  }
}
