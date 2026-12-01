package use_case.playlist;

import java.util.UUID;

public interface PlaylistInputBoundary {
    void load(String username);

    void create(String username, String name);

    void rename(String username, UUID playlistId, String name);

    void delete(String username, UUID playlistId);
}
