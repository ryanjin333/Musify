package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import entity.Playlist;
import entity.Song;
import interface_adapter.playlist.PlaylistPresenter;
import interface_adapter.playlist.PlaylistViewModel;
import interface_adapter.shuffle.ShufflePresenter;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.playlist.PlaylistInteractor;
import use_case.shuffle.ShuffleInteractor;

/** Verifies playlist operations with an externally identified song lacking optional metadata. */
class DiscoveredSongPlaylistTest {
  private static final String OWNER = "owner";
  private static final String ID = "musicbrainz:11111111-1111-4111-8111-111111111111";

  @TempDir
  Path directory;

  @Test
  void preservesIncompleteMetadataThroughAddShuffleAndReload() {
    final FilePlaylistDataAccessObject storage = new FilePlaylistDataAccessObject(directory);
    final PlaylistViewModel model = new PlaylistViewModel();
    final PlaylistPresenter presenter = new PlaylistPresenter(model);
    final PlaylistInteractor playlists = new PlaylistInteractor(storage, presenter);
    playlists.create(OWNER, "Discovered songs");
    final UUID selected = model.getSelectedId();
    assertNotNull(selected);
    final Song sample = SampleSongs.all().get(0);
    final Song discovered = new Song(ID, "Discovered song", "Unknown artist",
        "Unknown album", 0, null);
    playlists.addSong(OWNER, selected, sample);
    playlists.addSong(OWNER, selected, discovered);
    assertNull(model.getError());

    final ShuffleInteractor shuffle = new ShuffleInteractor(storage,
        new ShufflePresenter(presenter), new Random(4096));
    shuffle.execute(OWNER, selected);
    assertNull(model.getError());
    assertEquals(selected, model.getSelectedId());

    final FilePlaylistDataAccessObject reopened = new FilePlaylistDataAccessObject(directory);
    final List<Song> restored = reopened.findAll(OWNER).stream()
        .filter(playlist -> playlist.getId().equals(selected)).findFirst()
        .orElseThrow(() -> new AssertionError("Missing saved playlist")).getTracks();
    assertEquals(2, restored.size());
    assertEquals(ID, restored.get(0).getId());
    assertEquals(sample.getId(), restored.get(1).getId());
    final Song saved = restored.get(0);
    assertEquals("Discovered song", saved.getTitle());
    assertEquals("Unknown artist", saved.getArtist());
    assertEquals("Unknown album", saved.getAlbum());
    assertEquals(0, saved.getDurationSeconds());
    assertNull(saved.getArtwork());
    assertFalse(reopened.findAll("other-user").stream().map(Playlist::getTracks)
        .flatMap(List::stream).anyMatch(song -> ID.equals(song.getId())));
  }
}
