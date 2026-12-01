package use_case.playlist;

import entity.Playlist;

import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

/**
 * Handles creation, renaming, deletion, and listing of a user's playlists.
 */
public class PlaylistInteractor implements PlaylistInputBoundary {
    private final PlaylistDataAccessInterface dataAccessObject;
    private final PlaylistOutputBoundary presenter;

    public PlaylistInteractor(PlaylistDataAccessInterface dataAccessObject, PlaylistOutputBoundary presenter) {
        this.dataAccessObject = dataAccessObject;
        this.presenter = presenter;
    }

    @Override
    public void load(String username) {
        presentPlaylists(username, null);
    }

    @Override
    public void create(String username, String name) {
        final String trimmedName = name.trim();
        if (trimmedName.isEmpty()) {
            presenter.prepareFailView("Enter a playlist name.");
            return;
        }
        final Playlist playlist = new Playlist(trimmedName, Collections.emptyList());
        dataAccessObject.save(username, playlist);
        presentPlaylists(username, playlist.getId());
    }

    @Override
    public void rename(String username, UUID playlistId, String name) {
        final String trimmedName = name.trim();
        if (trimmedName.isEmpty()) {
            presenter.prepareFailView("Enter a playlist name.");
            return;
        }
        final Optional<Playlist> playlist = dataAccessObject.findAll(username).stream()
                .filter(item -> item.getId().equals(playlistId))
                .findFirst();
        if (!playlist.isPresent()) {
            presenter.prepareFailView("Playlist no longer exists.");
            return;
        }
        dataAccessObject.save(username, playlist.get().withName(trimmedName));
        presentPlaylists(username, playlistId);
    }

    @Override
    public void delete(String username, UUID playlistId) {
        dataAccessObject.delete(username, playlistId);
        presentPlaylists(username, null);
    }

    private void presentPlaylists(String username, UUID selectedId) {
        presenter.prepareSuccessView(dataAccessObject.findAll(username), selectedId);
    }
}
