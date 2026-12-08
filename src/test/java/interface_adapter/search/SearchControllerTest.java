package interface_adapter.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import use_case.search.SearchInteractor;
import use_case.search.SearchMode;

/** Tests controller requests through the real search input boundary. */
class SearchControllerTest {
  @Test
  void forwardsSearchToInteractor() {
    final List<String> queries = new ArrayList<>();
    final SearchViewModel model = new SearchViewModel();
    final SearchInteractor interactor = new SearchInteractor((query, mode) -> {
      queries.add(query);
      return Collections.emptyList();
    }, new SearchPresenter(model, Runnable::run));
    final SearchController controller = new SearchController(interactor);

    model.beginSearch("  Song  ");
    controller.search("  Song  ");

    assertEquals(Collections.singletonList("Song"), queries);
    assertEquals(SearchViewModel.Status.EMPTY, model.getStatus());
    assertEquals("Song", model.getQuery());
  }

  @Test
  void forwardsExplicitArtistMode() {
    final SearchViewModel model = new SearchViewModel();
    final SearchInteractor interactor = new SearchInteractor((query, mode) -> {
      assertEquals("Frank Ocean", query);
      assertEquals(SearchMode.ARTIST, mode);
      return Collections.emptyList();
    }, new SearchPresenter(model, Runnable::run));
    model.beginSearch("Frank Ocean");
    new SearchController(interactor).search("Frank Ocean", SearchMode.ARTIST);
    assertEquals(SearchViewModel.Status.EMPTY, model.getStatus());
  }

  @Test
  void forwardsBlankQueryForValidation() {
    final SearchViewModel model = new SearchViewModel();
    final SearchInteractor interactor = new SearchInteractor(
        (query, mode) -> fail("Invalid queries must not reach the data source"),
        new SearchPresenter(model, Runnable::run));
    model.beginSearch("   ");
    new SearchController(interactor).search("   ");

    assertEquals(SearchViewModel.Status.ERROR, model.getStatus());
    assertEquals("Enter a song title or artist to search.", model.getError());
    assertTrue(model.getSongs().isEmpty());
  }
}
