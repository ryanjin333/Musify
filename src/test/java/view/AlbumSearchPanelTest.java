package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Album;
import entity.Song;
import interface_adapter.album.AlbumController;
import interface_adapter.album.AlbumPresenter;
import interface_adapter.album.AlbumViewModel;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import use_case.album.AlbumDiscoveryException;
import use_case.album.AlbumSearchDataAccessInterface;
import use_case.album.AlbumSearchInteractor;
import use_case.album.AlbumTracksDataAccessInterface;
import use_case.album.AlbumTracksInteractor;

/** Exercises album discovery using real Swing components and controlled metadata sources. */
class AlbumSearchPanelTest {
  private static final int WAIT_SECONDS = 5;
  private final Album album = new Album("edition", "Album", "Artist", "2016", "CA", null);
  private final Song song = new Song("musicbrainz:recording", "Song", "Artist", "Album", 180, null);
  private final AtomicReference<Song> added = new AtomicReference<>();
  private AlbumViewModel model;
  private AlbumSearchPanel panel;

  @Test
  void searchesAndOpensEditionOffEventThreadAndAddsSelectedTrack() throws Exception {
    final AtomicBoolean updatesOnEdt = new AtomicBoolean(true);
    create((title, artist) -> {
      assertFalse(SwingUtilities.isEventDispatchThread());
      assertEquals("Album", title);
      assertEquals("", artist);
      return Collections.singletonList(album);
    }, selected -> {
      assertFalse(SwingUtilities.isEventDispatchThread());
      assertEquals(album, selected);
      return Collections.singletonList(song);
    });
    SwingUtilities.invokeAndWait(() -> {
      model.addListener(event -> {
        if (!SwingUtilities.isEventDispatchThread()) {
          updatesOnEdt.set(false);
        }
      });
      search();
    });
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      assertEquals(AlbumViewModel.Status.ALBUMS, model.getStatus());
      open();
    });
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      assertEquals(AlbumViewModel.Status.TRACKS, model.getStatus());
      assertEquals(Collections.singletonList(song), model.getTracks());
      list("Album tracks").setSelectedIndex(0);
      button("Add to playlist").doClick();
      assertEquals(song, added.get());
      button("Back to albums").doClick();
      assertEquals(AlbumViewModel.Status.ALBUMS, model.getStatus());
      assertEquals(Collections.singletonList(album), model.getAlbums());
      assertTrue(updatesOnEdt.get());
    });
  }

  @Test
  void returningDuringTrackLookupDiscardsLateResultsAndPreventsOverlap() throws Exception {
    final CountDownLatch entered = new CountDownLatch(1);
    final CountDownLatch release = new CountDownLatch(1);
    create((title, artist) -> Collections.singletonList(album), selected -> {
      entered.countDown();
      try {
        if (!release.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
          throw new AlbumDiscoveryException(new IllegalStateException("Test timeout"));
        }
      } catch (InterruptedException exception) {
        Thread.currentThread().interrupt();
        throw new AlbumDiscoveryException(exception);
      }
      return Collections.singletonList(song);
    });
    SwingUtilities.invokeAndWait(this::search);
    awaitCompletion();
    try {
      SwingUtilities.invokeAndWait(this::open);
      assertTrue(entered.await(WAIT_SECONDS, TimeUnit.SECONDS));
      SwingUtilities.invokeAndWait(() -> {
        assertTrue(panel.isBusy());
        button("Back to albums").doClick();
        assertEquals(AlbumViewModel.Status.ALBUMS, model.getStatus());
        assertTrue(field("Album title").isEnabled());
        list("Album editions").setSelectedIndex(0);
        assertFalse(button("View tracks").isEnabled());
      });
    } finally {
      release.countDown();
    }
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      assertEquals(AlbumViewModel.Status.ALBUMS, model.getStatus());
      assertTrue(model.getTracks().isEmpty());
      assertTrue(field("Album title").isEnabled());
      panel.resetSearch();
      assertEquals(AlbumViewModel.Status.IDLE, model.getStatus());
      assertTrue(model.getAlbums().isEmpty());
      assertEquals("", field("Album title").getText());
    });
  }

  @Test
  void closingDuringAlbumSearchDiscardsLateResults() throws Exception {
    final CountDownLatch entered = new CountDownLatch(1);
    final CountDownLatch release = new CountDownLatch(1);
    create((title, artist) -> {
      entered.countDown();
      try {
        if (!release.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
          throw new AlbumDiscoveryException(new IllegalStateException("Test timeout"));
        }
      } catch (InterruptedException exception) {
        Thread.currentThread().interrupt();
        throw new AlbumDiscoveryException(exception);
      }
      return Collections.singletonList(album);
    }, selected -> Collections.emptyList());
    try {
      SwingUtilities.invokeAndWait(this::search);
      assertTrue(entered.await(WAIT_SECONDS, TimeUnit.SECONDS));
      SwingUtilities.invokeAndWait(() -> {
        panel.resetSearch();
        assertEquals(AlbumViewModel.Status.IDLE, model.getStatus());
        assertTrue(field("Album title").isEnabled());
      });
    } finally {
      release.countDown();
    }
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      assertEquals(AlbumViewModel.Status.IDLE, model.getStatus());
      assertTrue(model.getAlbums().isEmpty());
      assertTrue(field("Album title").isEnabled());
    });
  }

  @Test
  void unexpectedTrackFailureReturnsToUsableAlbumResults() throws Exception {
    create((title, artist) -> Collections.singletonList(album), selected -> {
      throw new IllegalStateException("Unexpected failure");
    });
    SwingUtilities.invokeAndWait(this::search);
    awaitCompletion();
    SwingUtilities.invokeAndWait(this::open);
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      assertEquals(AlbumViewModel.Status.TRACK_ERROR, model.getStatus());
      assertFalse(button("Add to playlist").isEnabled());
      assertTrue(button("Search YouTube Music").isVisible());
      button("Back to albums").doClick();
      assertEquals(AlbumViewModel.Status.ALBUMS, model.getStatus());
      assertTrue(field("Album title").isEnabled());
      assertFalse(button("Search YouTube Music").isVisible());
    });
  }

  @Test
  void preservesPunctuationInTheYouTubeMusicQuery() {
    assertEquals("https://music.youtube.com/search?q=Pink+%2B+White+%26+Frank+Ocean",
        YouTubeMusicSearch.searchUri("Pink + White & Frank Ocean").toString());
  }

  @Test
  void doubleLeftClickOpensActualAlbumRowButNotEmptySpace() throws Exception {
    final AtomicInteger lookups = new AtomicInteger();
    create((title, artist) -> Collections.singletonList(album), selected -> {
      lookups.incrementAndGet();
      assertEquals(album, selected);
      return Collections.singletonList(song);
    });
    SwingUtilities.invokeAndWait(this::search);
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      final JList<?> editions = list("Album editions");
      editions.setSize(240, 240);
      editions.setSelectedIndex(0);
      final Rectangle bounds = editions.getCellBounds(0, 0);
      assertNotNull(bounds);
      click(editions, bounds.y + 5, 1, MouseEvent.BUTTON1);
      click(editions, bounds.y + 5, 2, MouseEvent.BUTTON3);
      click(editions, bounds.y + bounds.height + 5, 2, MouseEvent.BUTTON1);
      assertFalse(panel.isBusy());
      assertEquals(0, lookups.get());
      click(editions, bounds.y + 5, 2, MouseEvent.BUTTON1);
      assertTrue(panel.isBusy());
      click(editions, bounds.y + 5, 2, MouseEvent.BUTTON1);
    });
    awaitCompletion();
    SwingUtilities.invokeAndWait(() -> {
      assertEquals(1, lookups.get());
      assertEquals(AlbumViewModel.Status.TRACKS, model.getStatus());
      assertEquals(Collections.singletonList(song), model.getTracks());
    });
  }

  @Test
  void albumFieldsUseVisibleSelectionColors() throws Exception {
    create((title, artist) -> Collections.emptyList(), selected -> Collections.emptyList());
    SwingUtilities.invokeAndWait(() -> {
      final JTextField input = field("Album title");
      input.setText("Album");
      input.selectAll();
      assertEquals("Album", input.getSelectedText());
      assertEquals(LibraryStyle.MUTED, input.getSelectionColor());
      assertEquals(LibraryStyle.CANVAS, input.getSelectedTextColor());
      assertFalse(input.getBackground().equals(input.getSelectionColor()));
      panel.resetSearch();
    });
  }

  private void click(JList<?> list, int y, int count, int button) {
    list.dispatchEvent(new MouseEvent(list, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(),
        0, 10, y, count, false, button));
  }

  private void create(AlbumSearchDataAccessInterface source, AlbumTracksDataAccessInterface tracks)
      throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      model = new AlbumViewModel();
      final AlbumPresenter presenter = new AlbumPresenter(model, SwingUtilities::invokeLater);
      final AlbumController controller = new AlbumController(
          new AlbumSearchInteractor(source, presenter),
          new AlbumTracksInteractor(tracks, presenter));
      panel = new AlbumSearchPanel(controller, model, new CoverArtwork(() -> { }), added::set);
    });
  }

  private void search() {
    field("Album title").setText("Album");
    field("Album title").postActionEvent();
  }

  private void open() {
    list("Album editions").setSelectedIndex(0);
    button("View tracks").doClick();
  }

  private void awaitCompletion() throws Exception {
    final long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
    final AtomicBoolean busy = new AtomicBoolean(true);
    while (busy.get() && System.nanoTime() < deadline) {
      SwingUtilities.invokeAndWait(() -> busy.set(panel.isBusy()));
      if (busy.get()) {
        Thread.sleep(10);
      }
    }
    assertFalse(busy.get());
  }

  private JTextField field(String name) {
    return find(panel, JTextField.class, item -> name.equals(item.getAccessibleContext()
        .getAccessibleName()));
  }

  private JList<?> list(String name) {
    return find(panel, JList.class, item -> name.equals(item.getAccessibleContext()
        .getAccessibleName()));
  }

  private JButton button(String text) {
    return find(panel, JButton.class, item -> text.equals(item.getText()));
  }

  private static <T extends Component> T find(Container parent, Class<T> type,
      Predicate<T> condition) {
    final T found = findOrNull(parent, type, condition);
    assertNotNull(found, "Missing component: " + type.getSimpleName());
    return found;
  }

  private static <T extends Component> T findOrNull(Container parent, Class<T> type,
      Predicate<T> condition) {
    for (Component child : parent.getComponents()) {
      if (type.isInstance(child) && condition.test(type.cast(child))) {
        return type.cast(child);
      }
      if (child instanceof Container) {
        final T found = findOrNull((Container) child, type, condition);
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }
}
