package interface_adapter.playlist;

import use_case.playlist.PlaylistInputBoundary;

import java.util.UUID;

public class PlaylistController {
    private final PlaylistInputBoundary interactor;

    public PlaylistController(PlaylistInputBoundary interactor) {
        this.interactor = interactor;
    }

    public void load(String username) {
        interactor.load(username);
    }

    public void create(String username, String name) {
        interactor.create(username, name);
    }

    public void rename(String username, UUID playlistId, String name) {
        interactor.rename(username, playlistId, name);
    }

    public void delete(String username, UUID playlistId) {
        interactor.delete(username, playlistId);
    }
}
