package use_case.album;

/** Accepts requests to search for album editions. */
public interface AlbumSearchInputBoundary {
  /**
   * Searches for albums by title.
   *
   * @param query user-entered title
   */
  void execute(String query);
}
