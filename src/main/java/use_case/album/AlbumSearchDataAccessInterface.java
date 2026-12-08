package use_case.album;

import entity.Album;
import java.util.List;

/** Provides a source of searchable album editions. */
public interface AlbumSearchDataAccessInterface {
  /**
   * Finds album editions matching the supplied title.
   *
   * @param query validated search text
   * @return matching editions in source order, possibly empty
   * @throws AlbumDiscoveryException if the search fails
   */
  default List<Album> searchAlbums(String query) throws AlbumDiscoveryException {
    return searchAlbums(query, "");
  }

  /**
   * Finds editions by title and optional credited artist.
   *
   * @param query validated title
   * @param artist optional artist, or an empty string
   * @return matching editions
   * @throws AlbumDiscoveryException if the search fails
   */
  List<Album> searchAlbums(String query, String artist) throws AlbumDiscoveryException;
}
