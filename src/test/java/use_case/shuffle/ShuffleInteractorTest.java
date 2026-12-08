package use_case.shuffle;

import data_access.InMemoryPlaylistDataAccessObject;
import entity.Playlist;
import entity.Song;
import org.junit.jupiter.api.Test;
import use_case.StorageException;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class ShuffleInteractorTest {
    private static final String OWNER = "owner";

    private final InMemoryPlaylistDataAccessObject storage =
            new InMemoryPlaylistDataAccessObject();

    private final TestPresenter presenter = new TestPresenter();

    private final ShuffleInputBoundary interactor =
            new ShuffleInteractor(storage, presenter, new Random(42));

    private final Song firstSong =
            new Song("one", "First Song", "Artist", "Album", 180, null);

    private final Song secondSong =
            new Song("two", "Second Song", "Artist", "Album", 200, null);

    private final Song thirdSong =
            new Song("three", "Third Song", "Artist", "Album", 220, null);

    @Test
    void shufflesPlaylistWithoutLosingSongs() {
        final List<Song> originalTracks =
                Arrays.asList(firstSong, secondSong, thirdSong);

        final Playlist original =
                new Playlist("Road Trip", originalTracks);

        storage.save(OWNER, original);

        interactor.execute(OWNER, original.getId());

        final Playlist shuffled = findPlaylist(original.getId());

        assertEquals(original.getId(), shuffled.getId());
        assertEquals(original.getName(), shuffled.getName());
        assertEquals(originalTracks.size(), shuffled.getTracks().size());
        assertEquals(new HashSet<>(originalTracks), new HashSet<>(shuffled.getTracks()));
        assertNotEquals(originalTracks, shuffled.getTracks());
        assertEquals(originalTracks, original.getTracks());
        assertEquals(original.getId(), presenter.selectedId);
        assertNotNull(presenter.playlists);
        assertNull(presenter.error);
    }

    @Test
    void doesNotModifyOtherPlaylists() {
        final Playlist selected = new Playlist(
                "Selected", Arrays.asList(firstSong, secondSong, thirdSong));
        final Playlist other = new Playlist(
                "Other", Arrays.asList(thirdSong, firstSong, secondSong));

        storage.save(OWNER, selected);
        storage.save(OWNER, other);
        interactor.execute(OWNER, selected.getId());

        assertEquals(other.getTracks(), findPlaylist(other.getId()).getTracks());
    }

    @Test
    void rejectsEmptyPlaylist() {
        final Playlist empty = new Playlist("Empty", Collections.emptyList());
        storage.save(OWNER, empty);
        interactor.execute(OWNER, empty.getId());

        assertEquals("A playlist needs at least two songs to be shuffled.", presenter.error);
        assertEquals(Collections.emptyList(), findPlaylist(empty.getId()).getTracks());
        assertNull(presenter.selectedId);
    }

    @Test
    void rejectsSingleSongPlaylist() {
        final Playlist single = new Playlist("Single", Collections.singletonList(firstSong));
        storage.save(OWNER, single);
        interactor.execute(OWNER, single.getId());

        assertEquals("A playlist needs at least two songs to be shuffled.", presenter.error);
        assertEquals(Collections.singletonList(firstSong), findPlaylist(single.getId()).getTracks());
        assertNull(presenter.selectedId);
    }

    @Test
    void rejectsMissingPlaylist() {
        interactor.execute(OWNER, UUID.randomUUID());

        assertEquals("Playlist no longer exists.", presenter.error);
        assertNull(presenter.selectedId);
    }

    @Test
    void cannotShuffleAnotherUsersPlaylist() {
        final Playlist original = new Playlist(
                "Private", Arrays.asList(firstSong, secondSong, thirdSong));
        storage.save(OWNER, original);
        interactor.execute("other", original.getId());

        assertEquals("Playlist no longer exists.", presenter.error);
        assertEquals(original.getTracks(), findPlaylist(original.getId()).getTracks());
        assertNull(presenter.selectedId);
    }

    @Test
    void handlesStorageFailure() {
        final Playlist playlist = new Playlist(
                "Road Trip", Arrays.asList(firstSong, secondSong, thirdSong));
        final InMemoryPlaylistDataAccessObject failingStorage =
                new InMemoryPlaylistDataAccessObject() {
                    @Override
                    public List<Playlist> findAll(String username) {
                        return Collections.singletonList(playlist);
                    }

                    @Override
                    public void save(String username, Playlist updated) {
                        throw new StorageException(new IllegalStateException("Storage unavailable"));
                    }
                };

        final ShuffleInputBoundary failingInteractor =
                new ShuffleInteractor(failingStorage, presenter, new Random(42));
        failingInteractor.execute(OWNER, playlist.getId());

        assertEquals("Could not access your saved playlists. Please check Musify's data folder.", presenter.error);
        assertNull(presenter.selectedId);
    }

    private Playlist findPlaylist(UUID playlistId) {
        return storage.findAll(OWNER).stream()
                .filter(playlist -> playlist.getId().equals(playlistId))
                .findFirst()
                .get();
    }

    private static final class TestPresenter implements ShuffleOutputBoundary {
        private List<Playlist> playlists;
        private UUID selectedId;
        private String error;

        @Override
        public void prepareSuccessView(List<Playlist> playlists, UUID selectedId) {
            this.playlists = playlists;
            this.selectedId = selectedId;
            this.error = null;
        }

        @Override
        public void prepareFailView(String error) {
            this.error = error;
        }
    }
}
