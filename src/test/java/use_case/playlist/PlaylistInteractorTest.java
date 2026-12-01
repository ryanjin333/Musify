package use_case.playlist;

import data_access.InMemoryPlaylistDataAccessObject;
import entity.Playlist;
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
