package interface_adapter.album;

import entity.Album;
import entity.Song;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Owns album discovery presentation state on the UI thread. */
public final class AlbumViewModel {
  /** Separate states for searching and opening an edition. */
  public enum Status {
    IDLE, SEARCHING, ALBUMS, LOADING_TRACKS, TRACKS, SEARCH_ERROR, TRACK_ERROR
  }

  private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
  private Status status = Status.IDLE;
  private List<Album> albums = Collections.emptyList();
  private List<Song> tracks = Collections.emptyList();
  private Album selected;
  private String error;

  public Status getStatus() {
    return status;
  }

  public List<Album> getAlbums() {
    return albums;
  }

  public List<Song> getTracks() {
    return tracks;
  }

  public Album getSelected() {
    return selected;
  }

  public String getError() {
    return error;
  }

  public void addListener(PropertyChangeListener listener) {
    changes.addPropertyChangeListener(listener);
  }

  /** Starts a new search and discards earlier album and track results. */
  public void beginSearch() {
    clear();
    change(Status.SEARCHING);
  }

  /** Keeps the album results while requesting a selected edition's tracks. */
  public void beginTracks(Album album) {
    selected = album;
    tracks = Collections.emptyList();
    error = null;
    change(Status.LOADING_TRACKS);
  }

  void showAlbums(List<Album> results) {
    if (status == Status.SEARCHING) {
      albums = Collections.unmodifiableList(new ArrayList<>(results));
      change(Status.ALBUMS);
    }
  }

  void showTracks(Album album, List<Song> results) {
    if (status == Status.LOADING_TRACKS && selected == album) {
      tracks = Collections.unmodifiableList(new ArrayList<>(results));
      change(Status.TRACKS);
    }
  }

  /** Applies a failure only if an operation is still awaiting presentation. */
  public void showError(String message) {
    if (status == Status.SEARCHING || status == Status.LOADING_TRACKS) {
      error = message;
      change(status == Status.SEARCHING ? Status.SEARCH_ERROR : Status.TRACK_ERROR);
    }
  }

  /** Returns to retained album results without applying an obsolete track outcome. */
  public void back() {
    selected = null;
    tracks = Collections.emptyList();
    error = null;
    change(Status.ALBUMS);
  }

  /** Discards the presentation state when the picker closes or the session changes. */
  public void reset() {
    clear();
    change(Status.IDLE);
  }

  private void clear() {
    albums = Collections.emptyList();
    tracks = Collections.emptyList();
    selected = null;
    error = null;
  }

  private void change(Status next) {
    status = next;
    changes.firePropertyChange("state", null, status);
  }
}
