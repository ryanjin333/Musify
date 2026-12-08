package use_case.search;

/** Input boundary for searching for songs. */
public interface SearchInputBoundary {
  /**
   * Searches for songs matching the supplied input.
   *
   * @param inputData the search text
   */
  void execute(SearchInputData inputData);
}
