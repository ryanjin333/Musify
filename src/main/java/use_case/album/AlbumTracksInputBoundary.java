package use_case.album;

import entity.Album;

/** Accepts requests to open a selected album edition. */
public interface AlbumTracksInputBoundary {
  /**
   * Retrieves the selected edition's tracks.
   *
   * @param album selected edition
   */
  void execute(Album album);
}
