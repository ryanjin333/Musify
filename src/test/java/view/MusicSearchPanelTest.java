package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Song;
import interface_adapter.search.SearchController;
import interface_adapter.search.SearchPresenter;
import interface_adapter.search.SearchViewModel;
import java.awt.Component;
import java.awt.Container;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import use_case.search.SearchDataAccessInterface;
import use_case.search.SearchException;
import use_case.search.SearchInteractor;
import use_case.search.SearchMode;

/** Exercises the Swing search lifecycle without a live API or a displayed window. */
class MusicSearchPanelTest {
  private static final int WAIT_SECONDS = 5;
  private SearchViewModel model;
  private MusicSearchPanel panel;

  @Test
  void searchesInBackgroundAndPresentsOnEventThread() throws Exception {
    final CountDownLatch entered = new CountDownLatch(1);
    final CountDownLatch release = new CountDownLatch(1);
    final AtomicBoolean eventThreadOnly = new AtomicBoolean(true);
    createPanel((query, mode) -> {
      assertFalse(SwingUtilities.isEventDispatchThread());
      entered.countDown();
      awaitRelease(release);
      return Collections.singletonList(song(query));
    });
    try {
      SwingUtilities.invokeAndWait(() -> {
        model.addListener(event -> {
          if (!SwingUtilities.isEventDispatchThread()) {
            eventThreadOnly.set(false);
          }
        });
        panel.submitSearch("First");
      });
      assertTrue(entered.await(WAIT_SECONDS, TimeUnit.SECONDS));
      SwingUtilities.invokeAndWait(() -> {
        assertTrue(panel.isSearchRunning());
        assertEquals(SearchViewModel.Status.LOADING, model.getStatus());
      });
    } finally {
      release.countDown();
    }
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      assertEquals(SearchViewModel.Status.RESULTS, model.getStatus());
      assertEquals("First", model.getSongs().get(0).getTitle());
      assertTrue(eventThreadOnly.get());
    });
  }

  @Test
  void resetDiscardsOldResultsAndBlocksOverlappingSearch() throws Exception {
    final CountDownLatch entered = new CountDownLatch(1);
    final CountDownLatch release = new CountDownLatch(1);
    final AtomicInteger calls = new AtomicInteger();
    createPanel((query, mode) -> {
      if (calls.incrementAndGet() == 1) {
        entered.countDown();
        awaitRelease(release);
      }
      return Collections.singletonList(song(query));
    });
    try {
      SwingUtilities.invokeAndWait(() -> panel.submitSearch("Old"));
      assertTrue(entered.await(WAIT_SECONDS, TimeUnit.SECONDS));
      SwingUtilities.invokeAndWait(() -> {
        panel.resetSearch();
        panel.submitSearch("Too early");
        assertTrue(panel.isSearchRunning());
        assertEquals(SearchViewModel.Status.IDLE, model.getStatus());
        assertTrue(model.getSongs().isEmpty());
      });
    } finally {
      release.countDown();
    }
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      assertEquals(1, calls.get());
      assertEquals(SearchViewModel.Status.IDLE, model.getStatus());
      assertTrue(model.getSongs().isEmpty());
      panel.submitSearch("New");
    });
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      assertEquals(2, calls.get());
      assertEquals(SearchViewModel.Status.RESULTS, model.getStatus());
      assertEquals("New", model.getSongs().get(0).getTitle());
    });
  }

  @Test
  void typingWhileSearchingKeepsOnlyTheLatestQuery() throws Exception {
    final CountDownLatch entered = new CountDownLatch(1);
    final CountDownLatch release = new CountDownLatch(1);
    final CountDownLatch presented = new CountDownLatch(1);
    final AtomicInteger calls = new AtomicInteger();
    createPanel((query, mode) -> {
      if (calls.incrementAndGet() == 1) {
        entered.countDown();
        awaitRelease(release);
      }
      return Collections.singletonList(song(query));
    });
    try {
      SwingUtilities.invokeAndWait(() -> {
        model.addListener(event -> {
          if (model.getStatus() == SearchViewModel.Status.RESULTS) {
            presented.countDown();
          }
        });
        findTextField(panel).setText("Old");
      });
      assertTrue(entered.await(WAIT_SECONDS, TimeUnit.SECONDS));
      SwingUtilities.invokeAndWait(() -> {
        final JTextField input = findTextField(panel);
        assertTrue(input.isEnabled());
        input.setText("New");
        input.setText("Newest");
        assertEquals(SearchViewModel.Status.IDLE, model.getStatus());
      });
    } finally {
      release.countDown();
    }
    assertTrue(presented.await(WAIT_SECONDS, TimeUnit.SECONDS));
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      assertEquals(2, calls.get());
      assertEquals("Newest", model.getSongs().get(0).getTitle());
    });
  }

  @Test
  void releasesWorkerAndReportsUnexpectedFailure() throws Exception {
    createPanel((query, mode) -> {
      throw new IllegalStateException("Unexpected failure");
    });
    SwingUtilities.invokeAndWait(() -> panel.submitSearch("Song"));
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      assertFalse(panel.isSearchRunning());
      assertEquals(SearchViewModel.Status.ERROR, model.getStatus());
      assertEquals("Could not search for music. Please try again.", model.getError());
    });
  }

  @Test
  void submitsTitleAndArtistFromOneField() throws Exception {
    createPanel((query, mode) -> {
      assertEquals("Nights Frank Ocean", query);
      assertEquals(SearchMode.ALL, mode);
      return Collections.singletonList(song("Nights"));
    });
    SwingUtilities.invokeAndWait(() -> {
      final JTextField input = findTextField(panel);
      assertNotNull(input);
      input.setText("Nights Frank Ocean");
      input.postActionEvent();
    });
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      assertEquals(SearchViewModel.Status.RESULTS, model.getStatus());
      assertEquals("Nights", model.getSongs().get(0).getTitle());
    });
  }

  @Test
  void showsFallbackSongsInTheNormalSearchList() throws Exception {
    final Song ivy = new Song("youtube:x6QJPJO2w40", "Ivy", "Frank Ocean", "Blonde", 250, null);
    SwingUtilities.invokeAndWait(() -> {
      model = new SearchViewModel();
      final SearchPresenter presenter = new SearchPresenter(model, SwingUtilities::invokeLater);
      final SearchController controller = new SearchController(new SearchInteractor(
          (query, mode) -> Collections.emptyList(), (query, mode) -> {
            assertFalse(SwingUtilities.isEventDispatchThread());
            assertEquals("Ivy Frank Ocean", query);
            return Collections.singletonList(ivy);
          }, presenter));
      panel = new MusicSearchPanel(controller, model, new CoverArtwork(() -> { }),
          selected -> { });
      panel.submitSearch("Ivy Frank Ocean");
    });
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      assertEquals(SearchViewModel.Status.RESULTS, model.getStatus());
      assertEquals(Collections.singletonList(ivy), model.getSongs());
    });
  }

  @Test
  void songFieldUsesVisibleSelectionColors() throws Exception {
    createPanel((query, mode) -> Collections.emptyList());
    SwingUtilities.invokeAndWait(() -> {
      final JTextField input = findTextField(panel);
      assertNotNull(input);
      input.setText("Song");
      input.selectAll();
      assertEquals("Song", input.getSelectedText());
      assertEquals(LibraryStyle.MUTED, input.getSelectionColor());
      assertEquals(LibraryStyle.CANVAS, input.getSelectedTextColor());
      assertFalse(input.getBackground().equals(input.getSelectionColor()));
    });
  }

  private JTextField findTextField(Container parent) {
    for (Component child : parent.getComponents()) {
      if (child instanceof JTextField) {
        return (JTextField) child;
      }
      if (child instanceof Container) {
        final JTextField found = findTextField((Container) child);
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }

  private void createPanel(SearchDataAccessInterface source) throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      model = new SearchViewModel();
      final SearchPresenter presenter = new SearchPresenter(model, SwingUtilities::invokeLater);
      final SearchController controller = new SearchController(new SearchInteractor(source,
          presenter));
      panel = new MusicSearchPanel(controller, model, new CoverArtwork(() -> { }),
          selected -> { });
    });
  }

  private void awaitRelease(CountDownLatch release) throws SearchException {
    try {
      if (!release.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
        throw new SearchException(new IllegalStateException("Test worker timed out"));
      }
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new SearchException(exception);
    }
  }

  private void awaitCompletion() throws Exception {
    final long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
    final boolean[] running = {true};
    while (running[0] && System.nanoTime() < deadline) {
      SwingUtilities.invokeAndWait(() -> running[0] = panel.isSearchRunning());
      if (running[0]) {
        Thread.sleep(10);
      }
    }
    assertFalse(running[0], "Search worker did not finish in time");
  }

  private Song song(String title) {
    return new Song("id", title, "Artist", "Album", 180, null);
  }
}
