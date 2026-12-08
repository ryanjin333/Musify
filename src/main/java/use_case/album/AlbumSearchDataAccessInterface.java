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
  List<Album> searchAlbums(String query) throws AlbumDiscoveryException;
}
