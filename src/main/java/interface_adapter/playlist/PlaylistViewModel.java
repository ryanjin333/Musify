package interface_adapter.playlist;

import entity.Song;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class PlaylistViewModel {
    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private List<Entry> entries = Collections.emptyList();
    private UUID selectedId;
    private String error;

    public List<Entry> getEntries() {
        return entries;
    }

    public UUID getSelectedId() {
        return selectedId;
    }

    public String getError() {
        return error;
    }

    public void setPlaylists(List<Entry> entries, UUID selectedId) {
        this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        this.selectedId = selectedId;
        changes.firePropertyChange("playlists", null, this.entries);
    }

    public void setError(String error) {
        this.error = error;
        changes.firePropertyChange("error", null, error);
    }

    public void addListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener(listener);
    }

    public static final class Entry {
        private final UUID id;
        private final String name;
        private final List<Song> tracks;

        public Entry(UUID id, String name, List<Song> tracks) {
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

        @Override
        public String toString() {
            return name;
        }
    }
}
