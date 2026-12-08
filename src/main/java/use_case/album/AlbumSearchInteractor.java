package use_case.album;

import entity.Album;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Validates album search requests and presents matching editions. */
public final class AlbumSearchInteractor implements AlbumSearchInputBoundary {
  private final AlbumSearchDataAccessInterface dataAccess;
  private final AlbumSearchOutputBoundary presenter;

  /**
   * Constructs the album search use case.
   *
   * @param dataAccess source of album summaries
   * @param presenter output boundary
   */
  public AlbumSearchInteractor(AlbumSearchDataAccessInterface dataAccess,
      AlbumSearchOutputBoundary presenter) {
    this.dataAccess = dataAccess;
    this.presenter = presenter;
  }

  @Override
  public void execute(String query, String artist) {
    if (query == null || query.trim().isEmpty()) {
      presenter.prepareFailView("Enter an album title to search.");
      return;
    }
    final String title = query.trim();
    final List<Album> albums;
    try {
      albums = dataAccess.searchAlbums(title, artist == null ? "" : artist.trim());
    } catch (AlbumDiscoveryException exception) {
      presenter.prepareFailView("Could not search for albums. Please try again.");
      return;
    }
    presenter.prepareSuccessView(title, Collections.unmodifiableList(new ArrayList<>(albums)));
  }
}
