package use_case.album;

import entity.Album;
import entity.Song;
import java.util.List;

/** Presents the result of opening an album. */
public interface AlbumTracksOutputBoundary {
  /**
   * Presents tracks in album order, including an empty track list.
   *
   * @param album selected edition
   * @param songs read-only track list
   */
  void prepareSuccessView(Album album, List<Song> songs);

  /**
   * Presents a track retrieval failure.
   *
   * @param error user-facing message
   */
  void prepareFailView(String error);
}
