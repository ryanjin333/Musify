package data_access;

import entity.Playlist;
import use_case.playlist.PlaylistDataAccessInterface;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class InMemoryPlaylistDataAccessObject implements PlaylistDataAccessInterface {
    private final Map<String, Map<UUID, Playlist>> playlistsByUser = new HashMap<>();

    @Override
    public List<Playlist> findAll(String username) {
        return new ArrayList<>(playlistsFor(username).values());
    }

    @Override
    public void save(String username, Playlist playlist) {
        playlistsFor(username).put(playlist.getId(), playlist);
    }

    @Override
    public void delete(String username, UUID playlistId) {
        playlistsFor(username).remove(playlistId);
    }

    private Map<UUID, Playlist> playlistsFor(String username) {
        return playlistsByUser.computeIfAbsent(username, user -> {
            final Map<UUID, Playlist> playlists = new LinkedHashMap<>();
            final Playlist sample = new Playlist("Sample Playlist",
                    Arrays.asList("One More Time — Daft Punk", "Dreams — Fleetwood Mac"));
            playlists.put(sample.getId(), sample);
            return playlists;
        });
    }
}
