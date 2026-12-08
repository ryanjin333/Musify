package interface_adapter.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Song;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests search state transitions and notifications. */
class SearchViewModelTest {
  @Test
  void startsIdleAndClearsStateOnReset() {
    final SearchViewModel model = new SearchViewModel();
    assertEquals(SearchViewModel.Status.IDLE, model.getStatus());
    assertEquals("", model.getQuery());
    assertNull(model.getError());
    assertTrue(model.getSongs().isEmpty());

    model.beginSearch("Song");
    model.showError("Unavailable");
    model.reset();
    model.showError("Late failure");

    assertEquals(SearchViewModel.Status.IDLE, model.getStatus());
    assertEquals("", model.getQuery());
    assertNull(model.getError());
    assertTrue(model.getSongs().isEmpty());
  }

  @Test
  void notifiesListenersAfterStateUpdatesAndClearsOldResults() {
    final SearchViewModel model = new SearchViewModel();
    final Song song = new Song("test:1", "Song", "Artist", "Album", 180, null);
    final List<SearchViewModel.Status> states = new ArrayList<>();
    model.addListener(event -> {
      assertEquals(SearchViewModel.STATE_PROPERTY, event.getPropertyName());
      assertEquals(model.getStatus(), event.getNewValue());
      states.add(model.getStatus());
      if (model.getStatus() == SearchViewModel.Status.LOADING) {
        assertTrue(model.getSongs().isEmpty());
        assertNull(model.getError());
      }
    });

    model.beginSearch("Song");
    final List<Song> results = new ArrayList<>(Collections.singletonList(song));
    model.showResults("Song", results);
    results.clear();
    assertEquals(Collections.singletonList(song), model.getSongs());
    model.beginSearch("New song");
    model.showError("Unavailable");
    model.beginSearch("Retry");
    model.reset();

    assertEquals(Arrays.asList(SearchViewModel.Status.LOADING, SearchViewModel.Status.RESULTS,
        SearchViewModel.Status.LOADING, SearchViewModel.Status.ERROR,
        SearchViewModel.Status.LOADING, SearchViewModel.Status.IDLE), states);
  }
}
