package use_case.playlist;

import entity.Playlist;

import java.util.List;
import java.util.UUID;

public interface PlaylistDataAccessInterface {
    List<Playlist> findAll(String username);

    void save(String username, Playlist playlist);

    void delete(String username, UUID playlistId);
}
