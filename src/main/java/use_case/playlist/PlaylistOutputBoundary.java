package use_case.playlist;

import entity.Playlist;

import java.util.List;
import java.util.UUID;

public interface PlaylistOutputBoundary {
    void prepareSuccessView(List<Playlist> playlists, UUID selectedId);

    void prepareFailView(String error);
}
