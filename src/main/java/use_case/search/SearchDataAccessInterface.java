package use_case.search;

import entity.Song;
import java.util.List;

/** Provides access to a source of searchable music metadata. */
public interface SearchDataAccessInterface {
  /**
   * Finds songs matching plain search text.
   *
   * @param query the validated search text
   * @return matching songs, or an empty list if there are no matches
   * @throws SearchException if the search cannot be completed
   */
  List<Song> searchSongs(String query) throws SearchException;
}
