package entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public final class Playlist {
    private final UUID id;
    private final String name;
    private final List<String> tracks;

    public Playlist(String name, List<String> tracks) {
        this(UUID.randomUUID(), name, Collections.unmodifiableList(new ArrayList<>(tracks)));
    }

    private Playlist(UUID id, String name, List<String> tracks) {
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

    public List<String> getTracks() {
        return tracks;
    }

    public Playlist withName(String name) {
        return new Playlist(id, name, tracks);
    }
}
