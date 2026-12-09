package view;

import entity.Song;
import interface_adapter.search.SearchController;
import interface_adapter.search.SearchViewModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;

/** Displays online song searches and runs network operations outside the Swing event thread. */
final class MusicSearchPanel extends JPanel {
  private static final int ROW_HEIGHT = 52;
  private static final int COVER_SIZE = 36;
  private static final String SEARCH_FAILURE = "Could not search for music. Please try again.";

  private final SearchController controller;
  private final SearchViewModel viewModel;
  private final JTextField query = LibraryStyle.searchField("Song title or artist");
  private final JButton youtubeMusic = YouTubeMusicSearch.button(this, query::getText);
  private final JButton add = LibraryStyle.button("Add to playlist", LibraryStyle.SELECTED,
      LibraryStyle.TEXT);
  private final JTextArea message = new JTextArea(2, 1);
  private final DefaultListModel<Song> results = new DefaultListModel<>();
  private final JList<Song> songs = new JList<>(results);
  private final LiveSearch liveSearch;
  private SwingWorker<Void, Void> worker;

  MusicSearchPanel(SearchController controller, SearchViewModel viewModel, CoverArtwork artwork,
                   Consumer<Song> addSong) {
    super(new BorderLayout(0, 10));
    this.controller = controller;
    this.viewModel = viewModel;
    setOpaque(false);
    setBorder(BorderFactory.createEmptyBorder(16, 14, 14, 14));
    add(buildHeader(), BorderLayout.NORTH);

    songs.setBackground(LibraryStyle.SURFACE);
    songs.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    songs.setFixedCellHeight(ROW_HEIGHT);
    songs.setCellRenderer(new ResultRow(artwork));
    songs.getAccessibleContext().setAccessibleName("Song search results");
    add(new LibraryScrollPane(songs), BorderLayout.CENTER);
    add(add, BorderLayout.SOUTH);

    liveSearch = new LiveSearch(query, viewModel::reset, this::isSearchRunning,
        () -> submitSearch(query.getText()));
    songs.addListSelectionListener(event -> updateControls());
    add.addActionListener(event -> {
      final Song selected = songs.getSelectedValue();
      if (selected != null && viewModel.getStatus() == SearchViewModel.Status.RESULTS
          && !isSearchRunning()) {
        addSong.accept(selected);
      }
    });
    viewModel.addListener(event -> refreshResults());
    refreshResults();
  }

  private JPanel buildHeader() {
    final JPanel header = new JPanel(new BorderLayout(0, 8));
    header.setOpaque(false);
    header.add(LibraryStyle.label("Search music", 14, Font.BOLD, LibraryStyle.TEXT),
        BorderLayout.NORTH);

    header.add(query, BorderLayout.CENTER);

    message.setEditable(false);
    message.setFocusable(false);
    message.setOpaque(false);
    message.setLineWrap(true);
    message.setWrapStyleWord(true);
    message.setForeground(LibraryStyle.MUTED);
    message.setFont(query.getFont().deriveFont(12f));
    header.add(YouTubeMusicSearch.footer(message, youtubeMusic), BorderLayout.SOUTH);
    return header;
  }

  /** Starts a search only when the previous worker has fully completed. */
  void submitSearch(String text) {
    if (isSearchRunning()) {
      return;
    }
    worker = new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        controller.search(text);
        return null;
      }

      @Override
      protected void done() {
        finishSearch(this);
      }
    };
    viewModel.beginSearch(text);
    worker.execute();
  }

  private void finishSearch(SwingWorker<Void, Void> completed) {
    try {
      completed.get();
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      viewModel.showError(SEARCH_FAILURE);
    } catch (ExecutionException exception) {
      viewModel.showError(SEARCH_FAILURE);
    } finally {
      // The presenter has queued its update before the worker returned.
      worker = null;
      updateControls();
      liveSearch.runIfReady();
    }
  }

  /** Reports whether the worker is still reserved for an outstanding request. */
  boolean isSearchRunning() {
    return worker != null;
  }

  /** Discards the current results without prematurely releasing an active request. */
  void resetSearch() {
    query.setText("");
    liveSearch.cancel();
    viewModel.reset();
  }

  private void refreshResults() {
    results.clear();
    for (Song song : viewModel.getSongs()) {
      results.addElement(song);
    }
    updateControls();
  }

  private void updateControls() {
    final boolean busy = isSearchRunning();
    final SearchViewModel.Status status = viewModel.getStatus();
    youtubeMusic.setVisible(!busy && (status == SearchViewModel.Status.EMPTY
        || status == SearchViewModel.Status.ERROR));
    add.setEnabled(!busy && viewModel.getStatus() == SearchViewModel.Status.RESULTS
        && songs.getSelectedValue() != null);
    switch (status) {
      case LOADING:
        message.setText("Searching songs...");
        break;
      case RESULTS:
        message.setText(results.size() + (results.size() == 1 ? " result" : " results")
            + " · MusicBrainz");
        break;
      case EMPTY:
        message.setText("No linked songs found. Try another search.");
        break;
      case ERROR:
        message.setText(viewModel.getError() + " Press Enter to retry.");
        break;
      default:
        message.setText(busy || liveSearch.isPending() ? "Searching songs..."
            : "Enter a song title, an artist, or both.");
        break;
    }
  }

  private static final class ResultRow extends JPanel implements ListCellRenderer<Song> {
    private final JLabel title = LibraryStyle.label("", 13, Font.PLAIN, LibraryStyle.TEXT);
    private final JLabel details = LibraryStyle.label("", 11, Font.PLAIN, LibraryStyle.MUTED);
    private final JLabel cover = new JLabel();
    private final CoverArtwork artwork;

    ResultRow(CoverArtwork artwork) {
      super(new BorderLayout(8, 0));
      this.artwork = artwork;
      setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
      add(cover, BorderLayout.WEST);
      final JPanel metadata = new JPanel(new GridLayout(2, 1));
      metadata.setOpaque(false);
      metadata.add(title);
      metadata.add(details);
      add(metadata, BorderLayout.CENTER);
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends Song> list, Song song,
        int index, boolean selected, boolean focused) {
      setBackground(selected ? LibraryStyle.SELECTED : LibraryStyle.SURFACE);
      title.setText(song.getTitle());
      details.setText(LibraryStyle.artistAndYear(song.getArtist(), song.getReleaseYear()));
      setToolTipText(song.getAlbum());
      cover.setIcon(artwork.icon(song.getArtwork(), COVER_SIZE));
      return this;
    }
  }
}
