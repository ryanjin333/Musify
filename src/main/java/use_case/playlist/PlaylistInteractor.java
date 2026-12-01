package use_case.playlist;

import entity.Playlist;
import entity.Song;
import use_case.StorageException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Manages a user's playlists and the songs in them.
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
        withStorage(() -> presentPlaylists(username, null));
    }

    @Override
    public void create(String username, String name) {
        final String trimmedName = name.trim();
        if (trimmedName.isEmpty()) {
            presenter.prepareFailView("Enter a playlist name.");
            return;
        }
        final Playlist playlist = new Playlist(trimmedName, Collections.emptyList());
        withStorage(() -> savePlaylist(username, playlist));
    }

    @Override
    public void rename(String username, UUID playlistId, String name) {
        final String trimmedName = name.trim();
        if (trimmedName.isEmpty()) {
            presenter.prepareFailView("Enter a playlist name.");
            return;
        }
        withPlaylist(username, playlistId, playlist -> savePlaylist(username, playlist.withName(trimmedName)));
    }

    @Override
    public void delete(String username, UUID playlistId) {
        withStorage(() -> {
            dataAccessObject.delete(username, playlistId);
            presentPlaylists(username, null);
        });
    }

    @Override
    public void addSong(String username, UUID playlistId, Song song) {
        withPlaylist(username, playlistId, playlist -> {
            final List<Song> tracks = new ArrayList<>(playlist.getTracks());
            if (tracks.stream().anyMatch(track -> track.getId().equals(song.getId()))) {
                presenter.prepareFailView("This song is already in the playlist.");
                return;
            }
            tracks.add(song);
            savePlaylist(username, playlist.withTracks(tracks));
        });
    }

    @Override
    public void removeSong(String username, UUID playlistId, String songId) {
        withPlaylist(username, playlistId, playlist -> {
            final List<Song> tracks = new ArrayList<>(playlist.getTracks());
            if (!tracks.removeIf(track -> track.getId().equals(songId))) {
                presenter.prepareFailView("This song is no longer in the playlist.");
                return;
            }
            savePlaylist(username, playlist.withTracks(tracks));
        });
    }

    private void withPlaylist(String username, UUID playlistId, Consumer<Playlist> action) {
        withStorage(() -> {
            final Optional<Playlist> playlist = dataAccessObject.findAll(username).stream()
                    .filter(item -> item.getId().equals(playlistId))
                    .findFirst();
            if (playlist.isPresent()) {
                action.accept(playlist.get());
            }
            else {
                presenter.prepareFailView("Playlist no longer exists.");
            }
        });
    }

    private void withStorage(Runnable operation) {
        try {
            operation.run();
        }
        catch (StorageException exception) {
            presenter.prepareFailView("Could not access your saved playlists. Check Musify’s data folder.");
        }
    }

    private void savePlaylist(String username, Playlist playlist) {
        dataAccessObject.save(username, playlist);
        presentPlaylists(username, playlist.getId());
    }

    private void presentPlaylists(String username, UUID selectedId) {
        presenter.prepareSuccessView(dataAccessObject.findAll(username), selectedId);
    }
}
