package use_case.album;

/** Accepts requests to search for album editions. */
public interface AlbumSearchInputBoundary {
  /**
   * Searches for albums by title.
   *
   * @param query user-entered title
   */
  default void execute(String query) {
    execute(query, "");
  }

  /**
   * Searches by title with an optional artist restriction.
   *
   * @param query user-entered title
   * @param artist optional artist
   */
  void execute(String query, String artist);
}
