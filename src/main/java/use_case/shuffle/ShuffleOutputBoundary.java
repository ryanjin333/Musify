package use_case.shuffle;

import entity.Playlist;

import java.util.List;
import java.util.UUID;

/**
 * Output boundary for the playlist randomization use case.
 */
public interface ShuffleOutputBoundary {

    /**
     * Presents updated playlists after a successful shuffle.
     *
     * @param playlists the user's updated playlists
     * @param selectedId the identifier of the shuffled playlist
     */
    void prepareSuccessView(List<Playlist> playlists, UUID selectedId);

    /**
     * Presents an error when a shuffle cannot be completed.
     *
     * @param error the error message
     */
    void prepareFailView(String error);
}