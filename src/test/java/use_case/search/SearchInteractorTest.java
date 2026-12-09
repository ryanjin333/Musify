package use_case.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Song;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests song search behavior without contacting an external service. */
class SearchInteractorTest {
  private final TestDataAccess dataAccess = new TestDataAccess();
  private final TestPresenter presenter = new TestPresenter();
  private final SearchInputBoundary interactor = new SearchInteractor(dataAccess, presenter);
  private final Song first = new Song("one", "First", "Artist", "Album", 180, null);
  private final Song second = new Song("two", "Second", "Artist", "Album", 200, null);

  @Test
  void returnsMatchingSongsInSourceOrder() {
    dataAccess.songs = Arrays.asList(second, first);

    interactor.execute(new SearchInputData("  Artist  "));

    assertEquals("Artist", dataAccess.query);
    assertEquals(1, dataAccess.calls);
    assertNotNull(presenter.result);
    assertEquals("Artist", presenter.result.getQuery());
    assertEquals(Arrays.asList(second, first), presenter.result.getSongs());
    assertNull(presenter.error);
  }

  @Test
  void ranksExactTitleWithCreditedArtistAheadOfCovers() {
    final Song cover = new Song("cover", "Ivy (Frank Ocean Cover)", "Car Seat Headrest",
        "Album", 180, null);
    final Song other = new Song("other", "Grand Old Ivy", "Frank Loesser", "Album", 180, null);
    final Song original = new Song("original", "Ivy", "Frank Ocean", "Blonde", 249, null);
    dataAccess.songs = Arrays.asList(cover, other, original);

    interactor.execute(new SearchInputData("ivy frank"));
    assertEquals(Arrays.asList(original, cover, other), presenter.result.getSongs());
    assertEquals(Arrays.asList(cover, other, original), dataAccess.songs);

    interactor.execute(new SearchInputData("Frank Ocean — Ivy"));
    assertEquals(Arrays.asList(original, cover, other), presenter.result.getSongs());
  }

  @Test
  void returnsSuccessfulSearchWithNoMatches() {
    interactor.execute(new SearchInputData("Unknown song"));

    assertEquals(1, dataAccess.calls);
    assertNotNull(presenter.result);
    assertTrue(presenter.result.getSongs().isEmpty());
    assertNull(presenter.error);
  }

  @Test
  void rejectsEmptyQueryWithoutCallingDataAccess() {
    interactor.execute(new SearchInputData(""));

    assertInvalidQuery();
  }

  @Test
  void rejectsWhitespaceOnlyQueryWithoutCallingDataAccess() {
    interactor.execute(new SearchInputData(" \t "));

    assertInvalidQuery();
  }

  @Test
  void rejectsNullQueryWithoutCallingDataAccess() {
    interactor.execute(new SearchInputData(null));

    assertInvalidQuery();
  }

  @Test
  void usesFallbackOnlyWhenPrimaryHasNoSongsOrFails() {
    final TestDataAccess fallback = new TestDataAccess();
    fallback.songs = Collections.singletonList(second);
    final SearchInteractor search = new SearchInteractor(dataAccess, fallback, presenter);
    final SearchInputData input = new SearchInputData("Artist");

    dataAccess.songs = Collections.singletonList(first);
    search.execute(input);
    assertEquals(Collections.singletonList(first), presenter.result.getSongs());
    assertEquals(0, fallback.calls);

    dataAccess.songs = Collections.emptyList();
    search.execute(input);
    assertEquals(Collections.singletonList(second), presenter.result.getSongs());
    assertEquals("Artist", fallback.query);

    dataAccess.failure = true;
    search.execute(input);
    assertEquals(Collections.singletonList(second), presenter.result.getSongs());
    assertEquals(2, fallback.calls);
  }

  @Test
  void reportsDataSourceFailure() {
    dataAccess.failure = true;

    interactor.execute(new SearchInputData("Artist"));

    assertEquals(1, dataAccess.calls);
    assertEquals("Could not search for music. Please try again.", presenter.error);
    assertNull(presenter.result);
  }

  @Test
  void keepsSearchResultsIndependentOfSourceList() {
    final List<Song> source = new ArrayList<>(Collections.singletonList(first));
    dataAccess.songs = source;
    interactor.execute(new SearchInputData("First"));
    source.clear();

    assertEquals(Collections.singletonList(first), presenter.result.getSongs());
    assertThrows(UnsupportedOperationException.class,
        () -> presenter.result.getSongs().add(second));
  }

  private void assertInvalidQuery() {
    assertEquals(0, dataAccess.calls);
    assertEquals("Enter a song title or artist to search.", presenter.error);
    assertNull(presenter.result);
  }

  private static final class TestDataAccess implements SearchDataAccessInterface {
    private List<Song> songs = Collections.emptyList();
    private String query;
    private int calls;
    private boolean failure;

    @Override
    public List<Song> searchSongs(String query, SearchMode mode) throws SearchException {
      this.query = query;
      calls++;
      if (failure) {
        throw new SearchException(new IllegalStateException("Data source unavailable"));
      }
      return songs;
    }
  }

  private static final class TestPresenter implements SearchOutputBoundary {
    private SearchOutputData result;
    private String error;

    @Override
    public void prepareSuccessView(SearchOutputData outputData) {
      result = outputData;
      error = null;
    }

    @Override
    public void prepareFailView(String error) {
      this.error = error;
      result = null;
    }
  }
}
