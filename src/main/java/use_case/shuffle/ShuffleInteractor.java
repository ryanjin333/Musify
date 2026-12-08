package use_case.shuffle;

import entity.Playlist;
import entity.Song;
import use_case.StorageException;
import use_case.playlist.PlaylistDataAccessInterface;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Randomizes song order in user's selected playlist.
 */
public class ShuffleInteractor implements ShuffleInputBoundary {
    private final PlaylistDataAccessInterface dataAccessObject;
    private final ShuffleOutputBoundary presenter;
    private final Random random;

    public ShuffleInteractor(
            PlaylistDataAccessInterface dataAccessObject,
            ShuffleOutputBoundary presenter) {
        this(dataAccessObject, presenter, new Random());
    }

    public ShuffleInteractor(
            PlaylistDataAccessInterface dataAccessObject,
            ShuffleOutputBoundary presenter,
            Random random) {
        this.dataAccessObject = dataAccessObject;
        this.presenter = presenter;
        this.random = random;
    }

    @Override
    public void execute(String username, UUID playlistId) {
        try {
            final Optional<Playlist> selectedPlaylist =
                    dataAccessObject.findAll(username).stream()
                            .filter(playlist -> playlist.getId().equals(playlistId))
                            .findFirst();

            if (!selectedPlaylist.isPresent()) {
                presenter.prepareFailView("Playlist no longer exists.");
                return;
            }

            final Playlist playlist = selectedPlaylist.get();

            if (playlist.getTracks().size() < 2) {
                presenter.prepareFailView(
                        "A playlist needs at least two songs to be shuffled.");
                return;
            }

            final List<Song> shuffledTracks =
                    new ArrayList<>(playlist.getTracks());

            Collections.shuffle(shuffledTracks, random);

            final Playlist shuffledPlaylist =
                    playlist.withTracks(shuffledTracks);

            dataAccessObject.save(username, shuffledPlaylist);

            presenter.prepareSuccessView(
                    dataAccessObject.findAll(username),
                    shuffledPlaylist.getId());
        } catch (StorageException exception) {
            presenter.prepareFailView(
                    "Could not access your saved playlists. Please check Musify's data folder.");
        }
    }
}
