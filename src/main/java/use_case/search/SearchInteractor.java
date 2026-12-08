package use_case.search;

import entity.Song;
import java.util.List;

/** Validates song searches and presents their results. */
public final class SearchInteractor implements SearchInputBoundary {
  private final SearchDataAccessInterface dataAccessObject;
  private final SearchOutputBoundary presenter;

  /**
   * Creates a search use case with its data source and presenter.
   *
   * @param dataAccessObject the searchable music source
   * @param presenter the search output boundary
   */
  public SearchInteractor(SearchDataAccessInterface dataAccessObject,
                          SearchOutputBoundary presenter) {
    this.dataAccessObject = dataAccessObject;
    this.presenter = presenter;
  }

  @Override
  public void execute(SearchInputData inputData) {
    final String rawQuery = inputData.getQuery();
    if (rawQuery == null || rawQuery.trim().isEmpty()) {
      presenter.prepareFailView("Enter a song title or artist to search.");
      return;
    }

    final String query = rawQuery.trim();
    final List<Song> songs;
    try {
      songs = dataAccessObject.searchSongs(query, inputData.getMode());
    } catch (SearchException exception) {
      presenter.prepareFailView("Could not search for music. Please try again.");
      return;
    }
    presenter.prepareSuccessView(new SearchOutputData(query, songs));
  }
}
