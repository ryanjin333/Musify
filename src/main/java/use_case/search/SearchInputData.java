package use_case.search;

/** Contains the text entered by a user searching for music. */
public final class SearchInputData {
  private final String query;

  /**
   * Creates the input for a song search.
   *
   * @param query the user's search text
   */
  public SearchInputData(String query) {
    this.query = query;
  }

  String getQuery() {
    return query;
  }
}
