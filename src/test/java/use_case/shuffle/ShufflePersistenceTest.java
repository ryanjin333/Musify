package use_case.shuffle;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import data_access.FilePlaylistDataAccessObject;
import entity.Playlist;
import entity.Song;
import interface_adapter.playlist.PlaylistPresenter;
import interface_adapter.playlist.PlaylistViewModel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.playlist.PlaylistInteractor;

class ShufflePersistenceTest {
  private static final String OWNER = "owner";

  @TempDir
  Path directory;

  @Test
  void shuffledPlaybackLeavesSavedPlaylistOrderUnchanged() throws Exception {
    final FilePlaylistDataAccessObject storage = new FilePlaylistDataAccessObject(directory);
    final Song first = new Song("one", "First", "Artist", "Album", 180, null);
    final Song second = new Song("two", "Second", "Artist", "Album", 200, null);
    final Song third = new Song("three", "Third", "Artist", "Album", 220, null);
    final Playlist selected = new Playlist("Road Trip", Arrays.asList(first, second, third));
    final Playlist other = new Playlist("Other", Arrays.asList(third, first));
    storage.save(OWNER, selected);
    storage.save(OWNER, other);
    storage.save("other-user", selected);
    final byte[] before = Files.readAllBytes(library(OWNER));
    final byte[] otherBefore = Files.readAllBytes(library("other-user"));
    final ShuffleInteractor shuffle = new ShuffleInteractor(new Random(42));
    shuffle.start(selected.getTracks().size(), 2, true);
    while (shuffle.hasNext()) {
      shuffle.next();
    }
    shuffle.setEnabled(false);
    shuffle.clear();
    assertArrayEquals(before, Files.readAllBytes(library(OWNER)));
    assertArrayEquals(otherBefore, Files.readAllBytes(library("other-user")));
    final FilePlaylistDataAccessObject reopened = new FilePlaylistDataAccessObject(directory);
    assertEquals(Arrays.asList("one", "two", "three"),
        ids(reopened.findAll(OWNER).stream().filter(p -> p.getId().equals(selected.getId()))
            .findFirst().orElseThrow(AssertionError::new).getTracks()));
  }

  @Test
  void reportsUnreadableStorageWithoutOverwritingIt() throws Exception {
    final FilePlaylistDataAccessObject storage = new FilePlaylistDataAccessObject(directory);
    storage.save(OWNER, new Playlist("Road Trip", Collections.emptyList()));
    final byte[] corrupted = "invalid json".getBytes(StandardCharsets.UTF_8);
    Files.write(library(OWNER), corrupted);
    final PlaylistViewModel model = new PlaylistViewModel();
    new PlaylistInteractor(storage, new PlaylistPresenter(model)).load(OWNER);
    assertEquals("Could not access your saved playlists. Check Musify’s data folder.",
        model.getError());
    assertNull(model.getSelectedId());
    assertArrayEquals(corrupted, Files.readAllBytes(library(OWNER)));
  }

  private Path library(String username) {
    return directory.resolve(UUID.nameUUIDFromBytes(username.getBytes(StandardCharsets.UTF_8))
        + ".json");
  }

  private List<String> ids(List<Song> tracks) {
    return tracks.stream().map(Song::getId).collect(Collectors.toList());
  }
}
