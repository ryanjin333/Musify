package use_case.search;

import java.util.Objects;

/** Contains the text entered by a user searching for music. */
public final class SearchInputData {
  private final String query;
  private final SearchMode mode;

  /**
   * Creates the input for a song search.
   *
   * @param query the user's search text
   */
  public SearchInputData(String query) {
    this(query, SearchMode.ALL);
  }

  /**
   * Creates a search with an explicit metadata field.
   *
   * @param query the user's search text
   * @param mode the fields to match
   */
  public SearchInputData(String query, SearchMode mode) {
    this.query = query;
    this.mode = Objects.requireNonNull(mode);
  }

  String getQuery() {
    return query;
  }

  SearchMode getMode() {
    return mode;
  }
}
