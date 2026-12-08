package use_case.search;

/** Output boundary for song search results and errors. */
public interface SearchOutputBoundary {
  /**
   * Presents a successful search, including searches with no matches.
   *
   * @param outputData the query and matching songs
   */
  void prepareSuccessView(SearchOutputData outputData);

  /**
   * Presents an unsuccessful search.
   *
   * @param error the message to display to the user
   */
  void prepareFailView(String error);
}
