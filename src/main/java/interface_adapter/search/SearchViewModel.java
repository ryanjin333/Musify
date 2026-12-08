package interface_adapter.search;

import entity.Song;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Holds the current song search state; accessed on the UI thread in the application. */
public final class SearchViewModel {
  /** The mutually exclusive states of the search panel. */
  public enum Status {
    IDLE, LOADING, RESULTS, EMPTY, ERROR
  }

  public static final String STATE_PROPERTY = "state";

  private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
  private Status status = Status.IDLE;
  private String query = "";
  private List<Song> songs = Collections.emptyList();
  private String error;

  public Status getStatus() {
    return status;
  }

  public String getQuery() {
    return query;
  }

  public List<Song> getSongs() {
    return songs;
  }

  public String getError() {
    return error;
  }

  /**
   * Clears previous results and begins a search. The view must allow only one in-flight request.
   *
   * @param searchText the text being submitted
   */
  public void beginSearch(String searchText) {
    query = searchText == null ? "" : searchText.trim();
    songs = Collections.emptyList();
    error = null;
    updateStatus(Status.LOADING);
  }

  void showResults(String completedQuery, List<Song> results) {
    if (status == Status.LOADING) {
      query = completedQuery;
      songs = Collections.unmodifiableList(new ArrayList<>(results));
      error = null;
      updateStatus(songs.isEmpty() ? Status.EMPTY : Status.RESULTS);
    }
  }

  /**
   * Reports a failed search, including unexpected background execution failures.
   *
   * @param message the error to display
   */
  public void showError(String message) {
    if (status == Status.LOADING) {
      songs = Collections.emptyList();
      error = message;
      updateStatus(Status.ERROR);
    }
  }

  /** Clears the search state when it is no longer needed. */
  public void reset() {
    query = "";
    songs = Collections.emptyList();
    error = null;
    updateStatus(Status.IDLE);
  }

  /**
   * Registers a listener for changes to the search state.
   *
   * @param listener the listener to notify after each state update
   */
  public void addListener(PropertyChangeListener listener) {
    changes.addPropertyChangeListener(listener);
  }

  private void updateStatus(Status newStatus) {
    status = newStatus;
    changes.firePropertyChange(STATE_PROPERTY, null, status);
  }
}
