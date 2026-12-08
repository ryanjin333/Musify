package interface_adapter.search;

import use_case.search.SearchInputBoundary;
import use_case.search.SearchInputData;
import use_case.search.SearchMode;

/** Receives search requests and forwards them to the search use case. */
public final class SearchController {
  private final SearchInputBoundary interactor;

  /**
   * Creates a controller for the song search use case.
   *
   * @param interactor the search input boundary
   */
  public SearchController(SearchInputBoundary interactor) {
    this.interactor = interactor;
  }

  /**
   * Executes a search on the calling thread.
   *
   * @param query the text entered by the user
   */
  public void search(String query) {
    search(query, SearchMode.ALL);
  }

  /**
   * Executes a search with an explicit metadata field on the calling thread.
   *
   * @param query the text entered by the user
   * @param mode the fields to match
   */
  public void search(String query, SearchMode mode) {
    interactor.execute(new SearchInputData(query, mode));
  }
}
