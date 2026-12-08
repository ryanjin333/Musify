package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import entity.Album;
import entity.Playlist;
import entity.Song;
import interface_adapter.playlist.PlaylistPresenter;
import interface_adapter.playlist.PlaylistViewModel;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.album.AlbumDiscoveryException;
import use_case.playlist.PlaylistInteractor;
import use_case.search.SearchException;

/** Connects both MusicBrainz adapters, the track cache and actual playlist persistence. */
class AlbumPlaylistIntegrationTest {
  private static final String OWNER = "owner";
  private static final String RECORDING_ID = "11111111-1111-4111-8111-111111111111";
  private static final String RELEASE_ID = "22222222-2222-4222-8222-222222222222";
  private static final String SONG_ID = "musicbrainz:" + RECORDING_ID;

  @TempDir
  Path directory;

  @Test
  void rejectsSameRecordingDiscoveredThroughEitherSearchRoute()
      throws AlbumDiscoveryException, SearchException {
    final MusicBrainzClient client = client(new AtomicInteger());
    final MusicBrainzAlbumDataAccessObject albums = new MusicBrainzAlbumDataAccessObject(client);
    final Album album = albums.searchAlbums("Album", "Artist").get(0);
    final Song albumSong = new CachingAlbumTracksDataAccessObject(albums)
        .loadTracks(album).get(0);
    final Song searchSong = new MusicBrainzSearchDataAccessObject(client)
        .searchSongs("Recording title").get(0);
    assertEquals(SONG_ID, albumSong.getId());
    assertEquals(albumSong.getId(), searchSong.getId());
    assertEquals("Edition track title", albumSong.getTitle());
    assertEquals("Recording title", searchSong.getTitle());

    final FilePlaylistDataAccessObject storage = new FilePlaylistDataAccessObject(directory);
    final PlaylistViewModel model = new PlaylistViewModel();
    final PlaylistInteractor playlists =
        new PlaylistInteractor(storage, new PlaylistPresenter(model));
    playlists.create(OWNER, "Album tracks");
    final UUID id = model.getSelectedId();
    assertNotNull(id);
    playlists.addSong(OWNER, id, albumSong);
    assertNull(model.getError());
    playlists.addSong(OWNER, id, searchSong);
    assertEquals("This song is already in the playlist.", model.getError());
    assertEquals(1, find(storage, id).getTracks().size());
    assertEquals("Edition track title", find(storage, id).getTracks().get(0).getTitle());
  }

  @Test
  void reopensAlbumTracksFromCacheAndRestoresSavedMetadata() throws AlbumDiscoveryException {
    final AtomicInteger requests = new AtomicInteger();
    final MusicBrainzAlbumDataAccessObject albums =
        new MusicBrainzAlbumDataAccessObject(client(requests));
    final Album album = albums.searchAlbums("Album").get(0);
    final CachingAlbumTracksDataAccessObject proxy = new CachingAlbumTracksDataAccessObject(albums);
    final List<Song> tracks = proxy.loadTracks(album);
    assertEquals(tracks, proxy.loadTracks(album));
    assertEquals(2, requests.get());

    final FilePlaylistDataAccessObject storage = new FilePlaylistDataAccessObject(directory);
    final PlaylistViewModel model = new PlaylistViewModel();
    final PlaylistInteractor playlists =
        new PlaylistInteractor(storage, new PlaylistPresenter(model));
    playlists.create(OWNER, "Saved album track");
    final UUID id = model.getSelectedId();
    assertNotNull(id);
    playlists.addSong(OWNER, id, tracks.get(0));
    assertNull(model.getError());

    final FilePlaylistDataAccessObject reopened = new FilePlaylistDataAccessObject(directory);
    final List<Song> restored = find(reopened, id).getTracks();
    assertEquals(1, restored.size());
    final Song saved = restored.get(0);
    assertEquals(SONG_ID, saved.getId());
    assertEquals("Edition track title", saved.getTitle());
    assertEquals("Track artist", saved.getArtist());
    assertEquals("Album", saved.getAlbum());
    assertEquals(185, saved.getDurationSeconds());
    assertEquals(URI.create("https://coverartarchive.org/release/" + RELEASE_ID + "/front-250"),
        saved.getArtwork());
    assertFalse(reopened.findAll("other-user").stream().map(Playlist::getTracks)
        .flatMap(List::stream).anyMatch(song -> SONG_ID.equals(song.getId())));
  }

  private Playlist find(FilePlaylistDataAccessObject storage, UUID id) {
    return storage.findAll(OWNER).stream().filter(playlist -> playlist.getId().equals(id))
        .findFirst().orElseThrow(() -> new AssertionError("Missing playlist"));
  }

  private MusicBrainzClient client(AtomicInteger requests) {
    final OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
      requests.incrementAndGet();
      final String path = chain.request().url().encodedPath();
      final JSONObject body;
      switch (path) {
        case "/ws/2/release":
          body = new JSONObject().put("releases", new JSONArray().put(release()));
          break;
        case "/ws/2/release-group":
          body = new JSONObject().put("release-groups", new JSONArray().put(
              release().put("releases", new JSONArray().put(release()))));
          break;
        case "/ws/2/release/" + RELEASE_ID:
          final JSONObject track = new JSONObject().put("title", "Edition track title")
                  .put("length", 185000).put("artist-credit", credits("Track artist"))
                  .put("recording", recording());
          body = release().put("media", new JSONArray().put(new JSONObject()
                  .put("tracks", new JSONArray().put(track))));
          break;
        case "/ws/2/recording":
          body = new JSONObject().put("recordings", new JSONArray().put(recording()));
          break;
        default:
          throw new AssertionError("Unexpected endpoint: " + path);
      }
      return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
          .code(200).message("OK")
          .body(ResponseBody.create(body.toString(), MediaType.get("application/json"))).build();
    }).build();
    return new MusicBrainzClient(http);
  }

  private JSONObject release() {
    return new JSONObject().put("id", RELEASE_ID).put("title", "Album")
        .put("artist-credit", credits("Artist")).put("country", "XW");
  }

  private JSONObject recording() {
    return new JSONObject().put("id", RECORDING_ID).put("title", "Recording title")
        .put("length", 180000).put("artist-credit", credits("Artist"))
        .put("releases", new JSONArray().put(release()));
  }

  private JSONArray credits(String name) {
    return new JSONArray().put(new JSONObject().put("name", name));
  }
}
