package use_case.search;

import entity.Song;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Validates song searches and presents their results. */
public final class SearchInteractor implements SearchInputBoundary {
  private static final int PARTIAL_MATCH = 2;
  private final SearchDataAccessInterface source;
  private final SearchDataAccessInterface fallback;
  private final SearchOutputBoundary presenter;

  /**
   * Creates a search use case with its data source and presenter.
   *
   * @param dataAccessObject the searchable music source
   * @param presenter the search output boundary
   */
  public SearchInteractor(SearchDataAccessInterface dataAccessObject,
                          SearchOutputBoundary presenter) {
    this(dataAccessObject, (query, mode) -> Collections.emptyList(), presenter);
  }

  public SearchInteractor(SearchDataAccessInterface source, SearchDataAccessInterface fallback,
                          SearchOutputBoundary presenter) {
    this.source = source;
    this.fallback = fallback;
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
    final SearchMode mode = inputData.getMode();
    final List<Song> songs;
    try {
      songs = new ArrayList<>(findSongs(query, mode));
    } catch (SearchException exception) {
      presenter.prepareFailView("Could not search for music. Please try again.");
      return;
    }

    final String normalizedQuery = normalize(query);
    if (mode == SearchMode.ALL && !normalizedQuery.isEmpty()) {
      songs.sort(Comparator.comparingInt(song -> matchRank(song, normalizedQuery)));
    }
    presenter.prepareSuccessView(new SearchOutputData(query, songs));
  }

  private List<Song> findSongs(String query, SearchMode mode) throws SearchException {
    SearchException primaryFailure = null;
    try {
      final List<Song> matches = source.searchSongs(query, mode);
      if (!matches.isEmpty() || Thread.currentThread().isInterrupted()) {
        return matches;
      }
    } catch (SearchException exception) {
      if (Thread.currentThread().isInterrupted()) {
        throw exception;
      }
      primaryFailure = exception;
    }
    final List<Song> matches = fallback.searchSongs(query, mode);
    if (matches.isEmpty() && primaryFailure != null) {
      throw primaryFailure;
    }
    return matches;
  }

  private static int matchRank(Song song, String query) {
    final String title = normalize(song.getTitle());
    final String artist = normalize(song.getArtist());
    final boolean titleFirst = query.startsWith(title + " ")
        && matchesArtist(query.substring(title.length() + 1), artist);
    final boolean titleLast = query.endsWith(" " + title)
        && matchesArtist(query.substring(0, query.length() - title.length() - 1), artist);
    if (titleFirst || titleLast) {
      return 0;
    }
    return query.equals(title) || query.equals(artist) ? 1 : PARTIAL_MATCH;
  }

  private static boolean matchesArtist(String terms, String artist) {
    final String creditedArtist = " " + artist + " ";
    return Arrays.stream(terms.split(" "))
        .allMatch(word -> creditedArtist.contains(" " + word + " "));
  }

  private static String normalize(String text) {
    return Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
        .replaceAll("\\p{M}+", "")
        .replaceAll("[^\\p{L}\\p{N}]+", " ")
        .trim();
  }
}
