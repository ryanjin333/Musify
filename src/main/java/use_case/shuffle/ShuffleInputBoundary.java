package use_case.shuffle;

import java.util.UUID;

/**
 * Input boundary for the playlist randomization use case.
 */
public interface ShuffleInputBoundary {

    /**
     * Randomizes song order in the selected playlist.
     *
     * @param username the owner of the playlist
     * @param playlistId the unique identifier of the playlist
     */
    void execute(String username, UUID playlistId);
}