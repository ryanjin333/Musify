package use_case.playlist;

import entity.Song;

import java.util.UUID;

public interface PlaylistInputBoundary {
    void load(String username);

    void create(String username, String name);

    void rename(String username, UUID playlistId, String name);

    void delete(String username, UUID playlistId);
    void addSong(String username, UUID playlistId, Song song);

    void removeSong(String username, UUID playlistId, String songId);
}
