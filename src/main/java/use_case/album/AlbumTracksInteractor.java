package use_case.album;

import entity.Album;
import entity.Song;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Opens a selected album edition and presents its track list. */
public final class AlbumTracksInteractor implements AlbumTracksInputBoundary {
  private final AlbumTracksDataAccessInterface dataAccess;
  private final AlbumTracksOutputBoundary presenter;

  /**
   * Constructs the album track retrieval use case.
   *
   * @param dataAccess source of album tracks
   * @param presenter output boundary
   */
  public AlbumTracksInteractor(AlbumTracksDataAccessInterface dataAccess,
      AlbumTracksOutputBoundary presenter) {
    this.dataAccess = dataAccess;
    this.presenter = presenter;
  }

  @Override
  public void execute(Album album) {
    if (album == null) {
      presenter.prepareFailView("Select an album to view its songs.");
      return;
    }
    final List<Song> songs;
    try {
      songs = dataAccess.loadTracks(album);
    } catch (AlbumDiscoveryException exception) {
      presenter.prepareFailView("Could not load album songs. Please try again.");
      return;
    }
    presenter.prepareSuccessView(album, Collections.unmodifiableList(new ArrayList<>(songs)));
  }
}
