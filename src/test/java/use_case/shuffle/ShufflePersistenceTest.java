package use_case.shuffle;

import data_access.FilePlaylistDataAccessObject;
import entity.Playlist;
import entity.Song;
import interface_adapter.playlist.PlaylistPresenter;
import interface_adapter.playlist.PlaylistViewModel;
import interface_adapter.shuffle.ShuffleController;
import interface_adapter.shuffle.ShufflePresenter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ShufflePersistenceTest {
    private static final String OWNER = "owner";

    @TempDir
    Path directory;

    @Test
    void savesShuffledOrderAndRestoresItInNewStorageInstance() {
        final FilePlaylistDataAccessObject storage = new FilePlaylistDataAccessObject(directory);
        final Song first = new Song("one", "First", "Artist", "Album", 180, null);
        final Song second = new Song("two", "Second", "Artist", "Album", 200,
                URI.create("https://example.com/cover.jpg"));
        final Song third = new Song("three", "Third", "Artist", "Album", 220, null);
        final Playlist selected = new Playlist("Road Trip", Arrays.asList(first, second, third));
        final Playlist other = new Playlist("Other", Arrays.asList(third, first));
        storage.save(OWNER, selected);
        storage.save(OWNER, other);
        storage.save("other-user", selected);

        final PlaylistViewModel viewModel = new PlaylistViewModel();
        final ShuffleController controller = createController(storage, viewModel);
        controller.shuffle(OWNER, selected.getId());

        final List<String> expected = Arrays.asList("two", "one", "three");
        assertNotEquals(songIds(selected.getTracks()), expected);
        assertEquals(selected.getId(), viewModel.getSelectedId());
        assertNull(viewModel.getError());
        final PlaylistViewModel.Entry displayed = viewModel.getEntries().stream()
                .filter(entry -> entry.getId().equals(selected.getId())).findFirst().orElseThrow(
                        () -> new AssertionError("Expected playlist entry was not found"));
        assertEquals(expected, songIds(displayed.getTracks()));

        final FilePlaylistDataAccessObject reopened = new FilePlaylistDataAccessObject(directory);
        final Playlist restored = findPlaylist(reopened, OWNER, selected.getId());
        assertEquals(selected.getId(), restored.getId());
        assertEquals(selected.getName(), restored.getName());
        assertEquals(expected, songIds(restored.getTracks()));
        final Song restoredSecond = restored.getTracks().get(0);
        assertEquals(second.getTitle(), restoredSecond.getTitle());
        assertEquals(second.getArtist(), restoredSecond.getArtist());
        assertEquals(second.getAlbum(), restoredSecond.getAlbum());
        assertEquals(second.getDurationSeconds(), restoredSecond.getDurationSeconds());
        assertEquals(second.getArtwork(), restoredSecond.getArtwork());
        assertEquals(songIds(other.getTracks()),
                songIds(findPlaylist(reopened, OWNER, other.getId()).getTracks()));
        assertEquals(songIds(selected.getTracks()),
                songIds(findPlaylist(reopened, "other-user", selected.getId()).getTracks()));
    }

    @Test
    void reportsUnreadableStorageWithoutOverwritingIt() throws Exception {
        final FilePlaylistDataAccessObject storage = new FilePlaylistDataAccessObject(directory);
        final Playlist selected = new Playlist("Road Trip", Collections.emptyList());
        storage.save(OWNER, selected);
        final UUID key = UUID.nameUUIDFromBytes(OWNER.getBytes(StandardCharsets.UTF_8));
        final Path library = directory.resolve(key + ".json");
        final byte[] corrupted = "invalid json".getBytes(StandardCharsets.UTF_8);
        Files.write(library, corrupted);

        final PlaylistViewModel viewModel = new PlaylistViewModel();
        createController(storage, viewModel).shuffle(OWNER, selected.getId());

        assertEquals("Could not access your saved playlists. Please check Musify's data folder.",
                viewModel.getError());
        assertNull(viewModel.getSelectedId());
        assertArrayEquals(corrupted, Files.readAllBytes(library));
    }

    private ShuffleController createController(FilePlaylistDataAccessObject storage,
                                                PlaylistViewModel viewModel) {
        final ShufflePresenter presenter = new ShufflePresenter(new PlaylistPresenter(viewModel));
        return new ShuffleController(new ShuffleInteractor(storage, presenter, new Random(42)));
    }

    private Playlist findPlaylist(FilePlaylistDataAccessObject storage, String username, UUID id) {
        return storage.findAll(username).stream()
                .filter(playlist -> playlist.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Expected playlist was not found"));
    }

    private List<String> songIds(List<Song> tracks) {
        final List<String> ids = new ArrayList<>();
        for (Song song : tracks) {
            ids.add(song.getId());
        }
        return ids;
    }
}
