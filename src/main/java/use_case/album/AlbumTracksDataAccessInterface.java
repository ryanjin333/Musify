package use_case.album;

import entity.Album;
import entity.Song;
import java.util.List;

/** Retrieves the recordings belonging to a selected album edition. */
public interface AlbumTracksDataAccessInterface {
  /**
   * Loads songs in the album's track order.
   *
   * @param album selected edition
   * @return ordered songs, possibly empty
   * @throws AlbumDiscoveryException if retrieval fails
   */
  List<Song> loadTracks(Album album) throws AlbumDiscoveryException;
}
