package use_case.album;

import entity.Album;
import java.util.List;

/** Presents an album search outcome. */
public interface AlbumSearchOutputBoundary {
  /**
   * Presents matching editions, including an empty result.
   *
   * @param query validated search text
   * @param albums read-only results in source order
   */
  void prepareSuccessView(String query, List<Album> albums);

  /**
   * Presents a search failure.
   *
   * @param error user-facing message
   */
  void prepareFailView(String error);
}
