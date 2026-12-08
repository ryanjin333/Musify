package view;

import entity.Song;
import interface_adapter.search.SearchController;
import interface_adapter.search.SearchViewModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.plaf.basic.BasicArrowButton;
import javax.swing.plaf.basic.BasicComboBoxUI;
import use_case.search.SearchMode;

/** Displays online song searches and runs network operations outside the Swing event thread. */
final class MusicSearchPanel extends JPanel {
  private static final int ROW_HEIGHT = 52;
  private static final int COVER_SIZE = 36;
  private static final String SEARCH_FAILURE = "Could not search for music. Please try again.";

  private final SearchController controller;
  private final SearchViewModel viewModel;
  private final JTextField query = new JTextField();
  private final JComboBox<SearchMode> mode = new JComboBox<>(SearchMode.values());
  private final JButton search = LibraryStyle.button("Search", LibraryStyle.SELECTED,
      LibraryStyle.TEXT);
  private final JButton add = LibraryStyle.button("Add to playlist", LibraryStyle.SELECTED,
      LibraryStyle.TEXT);
  private final JTextArea message = new JTextArea(2, 1);
  private final DefaultListModel<Song> results = new DefaultListModel<>();
  private final JList<Song> songs = new JList<>(results);
  private SwingWorker<Void, Void> worker;

  MusicSearchPanel(SearchController controller, SearchViewModel viewModel, CoverArtwork artwork,
                   Consumer<Song> addSong, Runnable close) {
    super(new BorderLayout(0, 10));
    this.controller = controller;
    this.viewModel = viewModel;
    setOpaque(false);
    setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
    add(buildHeader(close), BorderLayout.NORTH);

    songs.setBackground(LibraryStyle.SURFACE);
    songs.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    songs.setFixedCellHeight(ROW_HEIGHT);
    songs.setCellRenderer(new ResultRow(artwork));
    songs.getAccessibleContext().setAccessibleName("MusicBrainz song results");
    add(new LibraryScrollPane(songs), BorderLayout.CENTER);
    add(add, BorderLayout.SOUTH);

    search.addActionListener(event -> submitSearch(query.getText()));
    query.addActionListener(event -> submitSearch(query.getText()));
    mode.addActionListener(event -> {
      if (!isSearchRunning()) {
        viewModel.reset();
      }
    });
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

  private JPanel buildHeader(Runnable close) {
    final JPanel header = new JPanel(new BorderLayout(0, 8));
    header.setOpaque(false);
    final JPanel title = new JPanel(new BorderLayout());
    title.setOpaque(false);
    title.add(LibraryStyle.label("Search music", 14, Font.BOLD, LibraryStyle.TEXT),
        BorderLayout.CENTER);
    final JButton dismiss = LibraryStyle.button("×", LibraryStyle.SELECTED, LibraryStyle.TEXT);
    dismiss.getAccessibleContext().setAccessibleName("Close music search");
    dismiss.addActionListener(event -> close.run());
    title.add(dismiss, BorderLayout.EAST);
    header.add(title, BorderLayout.NORTH);

    final JPanel input = new JPanel(new BorderLayout(6, 0));
    input.setOpaque(false);
    query.setPreferredSize(new Dimension(0, 30));
    query.setOpaque(true);
    query.setBackground(LibraryStyle.SELECTED);
    query.setForeground(LibraryStyle.TEXT);
    query.setCaretColor(LibraryStyle.TEXT);
    query.setSelectionColor(LibraryStyle.MUTED);
    query.setSelectedTextColor(LibraryStyle.CANVAS);
    query.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(LibraryStyle.MUTED, 1, true),
            BorderFactory.createEmptyBorder(4, 8, 4, 8)));
    query.getAccessibleContext().setAccessibleName("Song title or artist");
    input.add(query, BorderLayout.CENTER);
    input.add(search, BorderLayout.EAST);
    final JPanel fields = new JPanel(new BorderLayout(0, 6));
    fields.setOpaque(false);
    fields.add(buildModeSelector(), BorderLayout.NORTH);
    fields.add(input, BorderLayout.CENTER);
    header.add(fields, BorderLayout.CENTER);

    message.setEditable(false);
    message.setFocusable(false);
    message.setOpaque(false);
    message.setLineWrap(true);
    message.setWrapStyleWord(true);
    message.setForeground(LibraryStyle.MUTED);
    message.setFont(query.getFont().deriveFont(12f));
    header.add(message, BorderLayout.SOUTH);
    return header;
  }

  private JPanel buildModeSelector() {
    final JPanel selector = new JPanel(new BorderLayout(6, 0));
    selector.setOpaque(false);
    selector.add(LibraryStyle.label("Search by", 12, Font.PLAIN, LibraryStyle.MUTED),
            BorderLayout.WEST);

    mode.setUI(new BasicComboBoxUI() {
      @Override
      protected JButton createArrowButton() {
        return new BasicArrowButton(
                SwingConstants.SOUTH,
                LibraryStyle.SELECTED,
                LibraryStyle.SELECTED,
                LibraryStyle.TEXT,
                LibraryStyle.SELECTED);
      }
    });

    mode.setPreferredSize(new Dimension(0, 30));
    mode.setBackground(LibraryStyle.SELECTED);
    mode.setForeground(LibraryStyle.TEXT);
    mode.setBorder(BorderFactory.createLineBorder(LibraryStyle.MUTED, 1, true));
    mode.getAccessibleContext().setAccessibleName("Search by");

    mode.setRenderer((list, value, index, selected, focused) -> {
      final String text = value == SearchMode.ARTIST ? "Artist"
              : value == SearchMode.TITLE ? "Song title" : "All";
      final JLabel label = LibraryStyle.label(text, 12, Font.PLAIN, LibraryStyle.TEXT);
      label.setOpaque(true);
      label.setBackground(index == -1 || selected
              ? LibraryStyle.SELECTED : LibraryStyle.SURFACE);
      label.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
      return label;
    });

    selector.add(mode, BorderLayout.CENTER);
    return selector;
  }

  /** Starts a search only when the previous worker has fully completed. */
  void submitSearch(String text) {
    if (isSearchRunning()) {
      return;
    }
    final SearchMode selectedMode = (SearchMode) mode.getSelectedItem();
    worker = new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        controller.search(text, selectedMode);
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
    }
  }

  /** Reports whether the worker is still reserved for an outstanding request. */
  boolean isSearchRunning() {
    return worker != null;
  }

  /** Discards the current results without prematurely releasing an active request. */
  void resetSearch() {
    query.setText("");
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
    search.setEnabled(!busy);
    query.setEnabled(!busy);
    mode.setEnabled(!busy);
    add.setEnabled(!busy && viewModel.getStatus() == SearchViewModel.Status.RESULTS
        && songs.getSelectedValue() != null);
    switch (viewModel.getStatus()) {
      case LOADING:
        message.setText("Searching MusicBrainz...");
        break;
      case RESULTS:
        message.setText(results.size() + " results for " + viewModel.getQuery() + ".");
        break;
      case EMPTY:
        message.setText("No songs found. Try another search.");
        break;
      case ERROR:
        message.setText(viewModel.getError());
        break;
      default:
        message.setText(busy ? "Waiting for the previous search to finish."
            : "Enter a song title or artist.");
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
      details.setText(song.getArtist() + " · " + song.getAlbum());
      cover.setIcon(artwork.icon(song.getArtwork(), COVER_SIZE));
      return this;
    }
  }
}
