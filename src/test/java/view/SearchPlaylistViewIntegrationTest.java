package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Playlist;
import entity.Song;
import interface_adapter.album.AlbumController;
import interface_adapter.album.AlbumViewModel;
import interface_adapter.playlist.PlaylistController;
import interface_adapter.playlist.PlaylistPresenter;
import interface_adapter.playlist.PlaylistViewModel;
import interface_adapter.search.SearchController;
import interface_adapter.search.SearchPresenter;
import interface_adapter.search.SearchViewModel;
import interface_adapter.shuffle.ShuffleController;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import use_case.playlist.PlaylistDataAccessInterface;
import use_case.playlist.PlaylistInteractor;
import use_case.search.SearchInteractor;
import use_case.shuffle.ShuffleInteractor;
import use_case.spotify.SpotifyPlayback;
import use_case.suggestion.SuggestedSongsDataAccessInterface;
import use_case.suggestion.SuggestedSongsInteractor;

/** Verifies that a search result can be added through the real playlist view and use case. */
class SearchPlaylistViewIntegrationTest {
  private final SuggestedSongsInteractor suggestions =
      new SuggestedSongsInteractor(new SuggestedSongsDataAccessInterface() {
        @Override
        public List<Song> popularSongs() {
          return Collections.emptyList();
        }

        @Override
        public List<Song> relatedSongs(List<Song> playlistTracks) {
          return Collections.emptyList();
        }
      });

  @Test
  void addsSelectedSearchResultToCurrentPlaylistAndClearsSearchOnSignOut() throws Exception {
    final Playlist first = new Playlist("First", Collections.emptyList());
    final Playlist second = new Playlist("Second", Collections.emptyList());
    final TestStorage storage = new TestStorage(first, second);
    final Song discovered = new Song("musicbrainz:test", "Discovered", "Artist", "Album", 180,
        null);
    final SearchViewModel searchModel = new SearchViewModel();
    final CountDownLatch readyToAdd = new CountDownLatch(1);
    final PlaylistView[] view = new PlaylistView[1];
    SwingUtilities.invokeAndWait(() -> {
      final PlaylistViewModel playlistModel = new PlaylistViewModel();
      final PlaylistPresenter playlistPresenter = new PlaylistPresenter(playlistModel);
      final PlaylistController playlistController = new PlaylistController(
          new PlaylistInteractor(storage, playlistPresenter));
      final ShuffleController shuffleController = new ShuffleController(
          new ShuffleInteractor());
      final SearchController searchController = new SearchController(new SearchInteractor(
          (query, mode) -> Collections.singletonList(discovered),
          new SearchPresenter(searchModel, SwingUtilities::invokeLater)));
      view[0] = new PlaylistView(playlistController, shuffleController, playlistModel,
          suggestions, searchController, searchModel,
          new AlbumController((title, artist) -> { }, album -> { }), new AlbumViewModel());
      view[0].loadPlaylists("owner");
      findButton(view[0], "Add song").doClick();
      findButton(view[0], "Songs").doClick();
      final MusicSearchPanel panel = find(view[0], MusicSearchPanel.class, item -> true);
      final JButton add = findButton(panel, "Add to playlist");
      final JList<?> results = find(panel, JList.class, item -> true);
      final JList<?> playlists = find(view[0], JList.class, item ->
          item.getModel().getSize() == 2
              && item.getModel().getElementAt(0) instanceof PlaylistViewModel.Entry);
      add.addPropertyChangeListener("enabled", event -> {
        if (add.isEnabled()) {
          readyToAdd.countDown();
        }
      });
      searchModel.addListener(event -> {
        if (searchModel.getStatus() == SearchViewModel.Status.RESULTS) {
          results.setSelectedIndex(0);
        }
      });
      panel.submitSearch("Discovered");
      // Switch playlists before the queued presenter update can run on the EDT.
      playlists.setSelectedIndex(1);
    });
    assertTrue(readyToAdd.await(5, TimeUnit.SECONDS), "Search result never became selectable");
    SwingUtilities.invokeAndWait(() -> {
      final MusicSearchPanel panel = find(view[0], MusicSearchPanel.class, item -> true);
      findButton(panel, "Add to playlist").doClick();
      assertTrue(storage.findAll("owner").get(0).getTracks().isEmpty());
      final List<Song> tracks = storage.findAll("owner").get(1).getTracks();
      assertEquals(1, tracks.size());
      assertEquals(discovered.getId(), tracks.get(0).getId());
      view[0].clearSession();
      assertEquals(SearchViewModel.Status.IDLE, searchModel.getStatus());
      assertTrue(searchModel.getSongs().isEmpty());
    });
  }

  @Test
  void shuffleToggleIsPlaylistSpecificAndDoesNotSave() throws Exception {
    final Song firstSong = new Song("one", "First", "Artist", "Album", 180, null);
    final Song secondSong = new Song("two", "Second", "Artist", "Album", 180, null);
    final List<Song> songs = Arrays.asList(firstSong, secondSong);
    final Playlist first = new Playlist("First", songs);
    final Playlist second = new Playlist("Second", songs);
    final TestStorage storage = new TestStorage(first, second);
    SwingUtilities.invokeAndWait(() -> {
      final PlaylistViewModel model = new PlaylistViewModel();
      final PlaylistController controller = new PlaylistController(
          new PlaylistInteractor(storage, new PlaylistPresenter(model)));
      final PlaylistView view = new PlaylistView(controller,
          new ShuffleController(new ShuffleInteractor()), model, suggestions,
          new SearchController(input -> { }), new SearchViewModel(),
          new AlbumController((title, artist) -> { }, album -> { }), new AlbumViewModel());
      view.loadPlaylists("owner");
      final JButton shuffle = findButton(view, "Shuffle: Off");
      final JList<?> playlists = find(view, JList.class, item ->
          item.getModel().getSize() == 2
              && item.getModel().getElementAt(0) instanceof PlaylistViewModel.Entry);
      shuffle.doClick(0);
      assertEquals("Shuffle: On", shuffle.getText());
      playlists.setSelectedIndex(1);
      assertEquals("Shuffle: Off", shuffle.getText());
      playlists.setSelectedIndex(0);
      assertEquals("Shuffle: On", shuffle.getText());
      assertEquals(0, storage.saves);
      assertEquals(songs, storage.findAll("owner").get(0).getTracks());
      view.clearSession();
      view.loadPlaylists("owner");
      assertEquals("Shuffle: Off", shuffle.getText());
      view.clearSession();
    });
  }

  @Test
  void startsSpotifyPlaybackWithoutOpeningASidePanel() throws Exception {
    final Song track = new Song("spotify:track:test", "Track", "Artist", "Album", 180, null);
    final CountDownLatch started = new CountDownLatch(1);
    final SpotifyPlayback spotify = new SpotifyPlayback() {
      @Override
      public String play(Song selected) {
        assertEquals(track, selected);
        started.countDown();
        return selected.getId();
      }

      @Override
      public void setPlaying(boolean playing) { }

      @Override
      public void seek(int seconds) { }

      @Override
      public State state() {
        return new State(track.getId(), 1, 180, true, 0, "");
      }

      @Override
      public void close() { }
    };
    final PlaylistView[] views = new PlaylistView[1];
    try {
      SwingUtilities.invokeAndWait(() -> {
        final PlaylistViewModel model = new PlaylistViewModel();
        final PlaylistController controller = new PlaylistController(new PlaylistInteractor(
            new TestStorage(new Playlist("Demo", List.of(track))), new PlaylistPresenter(model)));
        final PlaylistView view = new PlaylistView(controller,
            new ShuffleController(new ShuffleInteractor()), model, suggestions,
            new SearchController(input -> { }), new SearchViewModel(),
            new AlbumController((title, artist) -> { }, album -> { }), new AlbumViewModel(),
            null, spotify, "", "");
        views[0] = view;
        view.loadPlaylists("owner");
        final Container library = (Container) view.getComponent(0);
        final BorderLayout layout = (BorderLayout) library.getLayout();
        final Component picker = layout.getLayoutComponent(BorderLayout.EAST);
        findButton(view, "Add song").doClick(0);
        assertTrue(picker.isVisible());
        final JList<?> tracks = find(view, JList.class, item -> item.getModel().getSize() == 1
            && item.getModel().getElementAt(0) instanceof Song);
        tracks.setSize(500, 200);
        final Rectangle row = tracks.getCellBounds(0, 0);
        tracks.dispatchEvent(new MouseEvent(tracks, MouseEvent.MOUSE_CLICKED,
            System.currentTimeMillis(), 0, row.x + 5, row.y + 5, 2, false, MouseEvent.BUTTON1));
        assertFalse(picker.isVisible());
      });
      assertTrue(started.await(5, TimeUnit.SECONDS), "Spotify never received the selected track");
    } finally {
      if (views[0] != null) {
        SwingUtilities.invokeAndWait(views[0]::clearSession);
      }
    }
  }

  @Test
  void playbackShuffleChangesPlayingPlaylistNotOtherSelectedPlaylist() throws Exception {
    final Song one = new Song("one", "First", "Artist", "Album", 180, null);
    final Song two = new Song("two", "Second", "Artist", "Album", 180, null);
    final List<Song> songs = Arrays.asList(one, two);
    final TestStorage storage = new TestStorage(new Playlist("First", songs),
        new Playlist("Second", songs));
    SwingUtilities.invokeAndWait(() -> {
      final PlaylistViewModel model = new PlaylistViewModel();
      final PlaylistView view = new PlaylistView(new PlaylistController(
          new PlaylistInteractor(storage, new PlaylistPresenter(model))),
          new ShuffleController(new ShuffleInteractor()), model, suggestions,
          new SearchController(input -> { }), new SearchViewModel(),
          new AlbumController((title, artist) -> { }, album -> { }), new AlbumViewModel());
      try {
        view.loadPlaylists("owner");
        final JList<?> tracks = find(view, JList.class, item -> item.getModel().getSize() == 2
            && item.getModel().getElementAt(0) instanceof Song);
        tracks.setSize(500, 200);
        final Rectangle row = tracks.getCellBounds(0, 0);
        tracks.dispatchEvent(new MouseEvent(tracks, MouseEvent.MOUSE_CLICKED,
            System.currentTimeMillis(), 0, row.x + 5, row.y + 5, 2, false, MouseEvent.BUTTON1));
        final JButton header = findButton(view, "Shuffle: Off");
        final JButton bottom = find(view, JButton.class, item -> "Shuffle playback: Off"
            .equals(item.getAccessibleContext().getAccessibleName()));
        assertTrue(bottom.isEnabled());
        header.doClick(0);
        assertTrue(bottom.isSelected());
        final JList<?> playlists = find(view, JList.class, item -> item.getModel().getSize() == 2
            && item.getModel().getElementAt(0) instanceof PlaylistViewModel.Entry);
        playlists.setSelectedIndex(1);
        assertEquals("Shuffle: Off", header.getText());
        bottom.doClick(0);
        assertEquals("Shuffle: Off", header.getText());
        bottom.doClick(0);
        playlists.setSelectedIndex(0);
        assertEquals("Shuffle: On", header.getText());
        assertEquals(0, storage.saves);
      } finally {
        view.clearSession();
      }
    });
  }

  private static JButton findButton(Container parent, String text) {
    return find(parent, JButton.class, button -> text.equals(button.getText()));
  }

  private static <T extends Component> T find(Container parent, Class<T> type,
      Predicate<T> condition) {
    final T found = findOrNull(parent, type, condition);
    assertNotNull(found, "Expected component was not found: " + type.getSimpleName());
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

  private static final class TestStorage implements PlaylistDataAccessInterface {
    private final List<Playlist> playlists;
    private int saves;

    TestStorage(Playlist... initialPlaylists) {
      playlists = new ArrayList<>(Arrays.asList(initialPlaylists));
    }

    @Override
    public List<Playlist> findAll(String username) {
      return new ArrayList<>(playlists);
    }

    @Override
    public void save(String username, Playlist playlist) {
      saves++;
      for (int i = 0; i < playlists.size(); i++) {
        if (playlists.get(i).getId().equals(playlist.getId())) {
          playlists.set(i, playlist);
          return;
        }
      }
      playlists.add(playlist);
    }

    @Override
    public void delete(String username, UUID playlistId) {
      playlists.removeIf(playlist -> playlist.getId().equals(playlistId));
    }
  }
}
