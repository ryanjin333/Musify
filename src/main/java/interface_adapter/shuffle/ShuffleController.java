package interface_adapter.shuffle;

import use_case.shuffle.ShuffleInputBoundary;

import java.util.UUID;

/**
 * Handles requests to randomize a playlist.
 */
public class ShuffleController {
    private final ShuffleInputBoundary interactor;

    /**
     * Creates a controller for the shuffle use case.
     *
     * @param interactor the shuffle input boundary
     */
    public ShuffleController(ShuffleInputBoundary interactor) {
        this.interactor = interactor;
    }

    /**
     * Requests randomization of user's selected playlist.
     *
     * @param username the playlist owner
     * @param playlistId the selected playlist identifier
     */
    public void shuffle(String username, UUID playlistId) {
        interactor.execute(username, playlistId);
    }
}
