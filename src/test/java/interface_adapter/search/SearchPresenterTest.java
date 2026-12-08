package interface_adapter.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Song;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import use_case.search.SearchException;
import use_case.search.SearchInputData;
import use_case.search.SearchInteractor;

/** Tests presentation outcomes using the actual search interactor and controlled data. */
class SearchPresenterTest {
  private final SearchViewModel model = new SearchViewModel();
  private final Song song = new Song("test:1", "Song", "Artist", "Album", 180, null);

  @Test
  void presentsSuccessfulSearch() {
    final SearchInteractor interactor = new SearchInteractor(
        (query, mode) -> Collections.singletonList(song),
        new SearchPresenter(model, Runnable::run));
    model.beginSearch("Song");
    interactor.execute(new SearchInputData("Song"));

    assertEquals(SearchViewModel.Status.RESULTS, model.getStatus());
    assertEquals("Song", model.getQuery());
    assertEquals(Collections.singletonList(song), model.getSongs());
    assertNull(model.getError());
  }

  @Test
  void presentsEmptySearchSeparatelyFromError() {
    final SearchInteractor interactor = new SearchInteractor(
        (query, mode) -> Collections.emptyList(), new SearchPresenter(model, Runnable::run));
    model.beginSearch("No matches");
    interactor.execute(new SearchInputData("No matches"));

    assertEquals(SearchViewModel.Status.EMPTY, model.getStatus());
    assertTrue(model.getSongs().isEmpty());
    assertNull(model.getError());
  }

  @Test
  void presentsFailureWithoutOldResults() {
    model.beginSearch("Song");
    model.showResults("Song", Collections.singletonList(song));
    model.beginSearch("Another song");
    final SearchInteractor interactor = new SearchInteractor((query, mode) -> {
      throw new SearchException(new IllegalStateException("Unavailable"));
    }, new SearchPresenter(model, Runnable::run));
    interactor.execute(new SearchInputData("Another song"));

    assertEquals(SearchViewModel.Status.ERROR, model.getStatus());
    assertEquals("Another song", model.getQuery());
    assertEquals("Could not search for music. Please try again.", model.getError());
    assertTrue(model.getSongs().isEmpty());
  }

  @Test
  void deliversResultsThroughDispatcher() {
    final List<Runnable> pending = new ArrayList<>();
    final SearchInteractor interactor = new SearchInteractor(
        (query, mode) -> Collections.singletonList(song), new SearchPresenter(model, pending::add));
    model.beginSearch("Song");
    interactor.execute(new SearchInputData("Song"));

    assertEquals(SearchViewModel.Status.LOADING, model.getStatus());
    assertEquals(1, pending.size());
    pending.get(0).run();
    assertEquals(SearchViewModel.Status.RESULTS, model.getStatus());
    assertEquals(Collections.singletonList(song), model.getSongs());
  }

  @Test
  void ignoresPendingResultsAfterReset() {
    final List<Runnable> pending = new ArrayList<>();
    final SearchInteractor interactor = new SearchInteractor(
        (query, mode) -> Collections.singletonList(song), new SearchPresenter(model, pending::add));
    model.beginSearch("Song");
    interactor.execute(new SearchInputData("Song"));
    model.reset();

    assertEquals(1, pending.size());
    pending.get(0).run();
    assertEquals(SearchViewModel.Status.IDLE, model.getStatus());
    assertTrue(model.getSongs().isEmpty());
    assertEquals("", model.getQuery());
  }
}
