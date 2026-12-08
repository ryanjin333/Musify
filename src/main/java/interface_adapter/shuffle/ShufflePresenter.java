package interface_adapter.shuffle;

import entity.Playlist;
import use_case.playlist.PlaylistOutputBoundary;
import use_case.shuffle.ShuffleOutputBoundary;

import java.util.List;
import java.util.UUID;

/**
 * Presents shuffle results through the shared playlist presentation logic.
 */
public class ShufflePresenter implements ShuffleOutputBoundary {
    private final PlaylistOutputBoundary playlistPresenter;

    /**
     * Creates a presenter that reuses existing playlist presentation logic.
     *
     * @param playlistPresenter shared playlist output boundary
     */
    public ShufflePresenter(PlaylistOutputBoundary playlistPresenter) {
        this.playlistPresenter = playlistPresenter;
    }

    @Override
    public void prepareSuccessView(List<Playlist> playlists, UUID selectedId) {
        playlistPresenter.prepareSuccessView(playlists, selectedId);
    }

    @Override
    public void prepareFailView(String error) {
        playlistPresenter.prepareFailView(error);
    }
}
