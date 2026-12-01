package use_case.playlist;

import data_access.InMemoryPlaylistDataAccessObject;
import entity.Playlist;
import entity.Song;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PlaylistInteractorTest {
    private final InMemoryPlaylistDataAccessObject storage = new InMemoryPlaylistDataAccessObject();
    private final TestPresenter presenter = new TestPresenter();
    private final PlaylistInputBoundary interactor = new PlaylistInteractor(storage, presenter);

    @Test
    void managesPlaylistsForTheirOwner() {
        interactor.create("owner", " Road Trip ");
        final UUID id = presenter.selectedId;
        assertNotNull(id);
        assertTrue(presenter.playlists.stream()
                .anyMatch(playlist -> playlist.getId().equals(id) && playlist.getName().equals("Road Trip")));

        interactor.rename("other", id, "Wrong owner");
        assertEquals("Playlist no longer exists.", presenter.error);
        interactor.delete("other", id);
        assertTrue(presenter.playlists.stream().noneMatch(playlist -> playlist.getId().equals(id)));

        interactor.rename("owner", id, "Weekend");
        assertEquals(id, presenter.selectedId);
        assertTrue(presenter.playlists.stream()
                .anyMatch(playlist -> playlist.getId().equals(id) && playlist.getName().equals("Weekend")));

        interactor.delete("owner", id);
        assertTrue(presenter.playlists.stream().noneMatch(playlist -> playlist.getId().equals(id)));
    }

    @Test
    void rejectsBlankNames() {
        interactor.load("owner");
        final int playlistCount = presenter.playlists.size();

        interactor.create("owner", "   ");
        assertEquals("Enter a playlist name.", presenter.error);
        assertEquals(playlistCount, storage.findAll("owner").size());
    }

    @Test
    void addsAndRemovesSongsByIdWithinOnePlaylist() {
        final Song song = new Song("one", "Song", "Artist", "Album", 195, null);
        final Song duplicate = new Song("one", "Updated title", "Artist", "Album", 195, null);
        interactor.create("owner", "First");
        final UUID first = presenter.selectedId;
        interactor.create("owner", "Second");
        final UUID second = presenter.selectedId;
        interactor.addSong("owner", first, song);
        interactor.addSong("owner", second, song);
        interactor.addSong("owner", first, duplicate);
        assertEquals("This song is already in the playlist.", presenter.error);

        interactor.removeSong("other", first, song.getId());
        assertEquals("Playlist no longer exists.", presenter.error);
        interactor.load("owner");
        assertEquals(1, playlist(first).getTracks().size());

        interactor.removeSong("owner", first, song.getId());
        assertEquals(first, presenter.selectedId);
        assertTrue(playlist(first).getTracks().isEmpty());
        assertEquals(song, playlist(second).getTracks().get(0));
    }

    private Playlist playlist(UUID id) {
        return presenter.playlists.stream().filter(playlist -> playlist.getId().equals(id)).findFirst().get();
    }

    private static final class TestPresenter implements PlaylistOutputBoundary {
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
