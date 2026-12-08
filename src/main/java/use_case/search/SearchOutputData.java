package use_case.search;

import entity.Song;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Contains the query and matching songs returned by a successful search. */
public final class SearchOutputData {
  private final String query;
  private final List<Song> songs;

  SearchOutputData(String query, List<Song> songs) {
    this.query = query;
    this.songs = Collections.unmodifiableList(new ArrayList<>(songs));
  }

  public String getQuery() {
    return query;
  }

  public List<Song> getSongs() {
    return songs;
  }
}
