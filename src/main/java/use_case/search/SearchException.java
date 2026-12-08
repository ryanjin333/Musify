package use_case.search;

/** Indicates that the music data source could not complete a search. */
public final class SearchException extends Exception {
  /**
   * Creates a search failure while preserving its original cause.
   *
   * @param cause the underlying failure
   */
  public SearchException(Throwable cause) {
    super(cause);
  }
}
