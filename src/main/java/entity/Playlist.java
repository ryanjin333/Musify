package entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public final class Playlist {
    private final UUID id;
    private final String name;
    private final List<Song> tracks;

    public Playlist(String name, List<Song> tracks) {
        this(UUID.randomUUID(), name, Collections.unmodifiableList(new ArrayList<>(tracks)));
    }

    private Playlist(UUID id, String name, List<Song> tracks) {
        this.id = id;
        this.name = name;
        this.tracks = tracks;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public List<Song> getTracks() {
        return tracks;
    }

    public Playlist withTracks(List<Song> tracks) {
        return new Playlist(id, name, Collections.unmodifiableList(new ArrayList<>(tracks)));
    }

    public Playlist withName(String name) {
        return new Playlist(id, name, tracks);
    }
}
