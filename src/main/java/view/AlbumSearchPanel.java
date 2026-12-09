package view;

import entity.Album;
import entity.Song;
import interface_adapter.album.AlbumController;
import interface_adapter.album.AlbumViewModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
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
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/** Displays release search results and the selected edition's ordered songs. */
final class AlbumSearchPanel extends JPanel {
  private final AlbumController controller;
  private final AlbumViewModel model;
  private final JTextField title = LibraryStyle.searchField("Album title");
  private final JButton back = button("Back to albums");
  private final JButton open = button("View tracks");
  private final JButton add = button("Add to playlist");
  private final JButton youtubeMusic;
  private final JTextArea message = new JTextArea(2, 1);
  private final DefaultListModel<Album> albums = new DefaultListModel<>();
  private final DefaultListModel<Song> tracks = new DefaultListModel<>();
  private final JList<Album> albumList = new JList<>(albums);
  private final JList<Song> trackList = new JList<>(tracks);
  private final CardLayout layout = new CardLayout();
  private final JPanel cards = new JPanel(layout);
  private final CardLayout actionLayout = new CardLayout();
  private final JPanel actions = new JPanel(actionLayout);
  private final LiveSearch liveSearch;
  private SwingWorker<Void, Void> worker;

  AlbumSearchPanel(AlbumController controller, AlbumViewModel model, CoverArtwork artwork,
      Consumer<Song> addSong) {
    super(new BorderLayout(0, 10));
    this.controller = controller;
    this.model = model;
    youtubeMusic = YouTubeMusicSearch.button(this, this::youtubeMusicQuery);
    setOpaque(false);
    setBorder(BorderFactory.createEmptyBorder(16, 14, 14, 14));
    add(header(), BorderLayout.NORTH);
    configureList(albumList, 56, new AlbumRow(artwork), "Album editions");
    configureList(trackList, 52, new TrackRow(), "Album tracks");
    cards.add(new LibraryScrollPane(albumList), "albums");
    cards.add(new LibraryScrollPane(trackList), "tracks");
    add(cards, BorderLayout.CENTER);
    actions.add(open, "albums");
    actions.add(add, "tracks");
    add(actions, BorderLayout.SOUTH);
    liveSearch = new LiveSearch(title, model::reset, this::isBusy, this::submitSearch);
    open.addActionListener(event -> openSelected());
    albumList.addMouseListener(new MouseAdapter() {
      @Override
      public void mouseClicked(MouseEvent event) {
        if (event.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(event)) {
          openAt(event);
        }
      }
    });
    back.addActionListener(event -> model.back());
    albumList.addListSelectionListener(event -> updateControls());
    trackList.addListSelectionListener(event -> updateControls());
    add.addActionListener(event -> {
      final Song selected = trackList.getSelectedValue();
      if (!isBusy() && model.getStatus() == AlbumViewModel.Status.TRACKS && selected != null) {
        addSong.accept(selected);
      }
    });
    model.addListener(event -> refresh());
    refresh();
  }

  private JPanel header() {
    final JPanel header = new JPanel(new BorderLayout(0, 8));
    header.setOpaque(false);
    header.add(LibraryStyle.label("Search albums", 14, Font.BOLD, LibraryStyle.TEXT),
        BorderLayout.NORTH);
    final JPanel input = new JPanel(new BorderLayout(0, 5));
    input.setOpaque(false);
    input.add(title, BorderLayout.CENTER);
    input.add(back, BorderLayout.SOUTH);
    header.add(input, BorderLayout.CENTER);
    message.setEditable(false);
    message.setFocusable(false);
    message.setOpaque(false);
    message.setLineWrap(true);
    message.setWrapStyleWord(true);
    message.setForeground(LibraryStyle.MUTED);
    message.setFont(title.getFont().deriveFont(12f));
    header.add(YouTubeMusicSearch.footer(message, youtubeMusic), BorderLayout.SOUTH);
    return header;
  }

  private static JButton button(String text) {
    return LibraryStyle.button(text, LibraryStyle.SELECTED, LibraryStyle.TEXT);
  }

  private static <T> void configureList(JList<T> list, int height, ListCellRenderer<T> renderer,
      String name) {
    list.setBackground(LibraryStyle.SURFACE);
    list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    list.setFixedCellHeight(height);
    list.setCellRenderer(renderer);
    list.getAccessibleContext().setAccessibleName(name);
  }

  private void submitSearch() {
    final String query = title.getText();
    start(model::beginSearch, () -> controller.search(query, ""));
  }

  private void openAt(MouseEvent event) {
    if (isBusy() || model.getStatus() != AlbumViewModel.Status.ALBUMS) {
      return;
    }
    final int index = albumList.locationToIndex(event.getPoint());
    final Rectangle bounds = index < 0 ? null : albumList.getCellBounds(index, index);
    if (bounds != null && bounds.contains(event.getPoint())) {
      albumList.setSelectedIndex(index);
      openSelected();
    }
  }

  private void openSelected() {
    final Album selected = albumList.getSelectedValue();
    if (!isBusy() && model.getStatus() == AlbumViewModel.Status.ALBUMS && selected != null) {
      start(() -> model.beginTracks(selected), () -> controller.open(selected));
    }
  }

  private void start(Runnable begin, Runnable operation) {
    worker = new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() {
        operation.run();
        return null;
      }

      @Override
      protected void done() {
        finish(this);
      }
    };
    begin.run();
    worker.execute();
  }

  private void finish(SwingWorker<Void, Void> completed) {
    try {
      completed.get();
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      model.showError("Could not complete album discovery. Please try again.");
    } catch (ExecutionException exception) {
      model.showError("Could not complete album discovery. Please try again.");
    } finally {
      worker = null;
      updateControls();
      liveSearch.runIfReady();
    }
  }

  boolean isBusy() {
    return worker != null;
  }

  void resetSearch() {
    title.setText("");
    liveSearch.cancel();
    model.reset();
  }

  private void refresh() {
    albums.clear();
    model.getAlbums().forEach(albums::addElement);
    tracks.clear();
    model.getTracks().forEach(tracks::addElement);
    final String card = isTrackPage() ? "tracks" : "albums";
    layout.show(cards, card);
    actionLayout.show(actions, card);
    updateControls();
  }

  private boolean isTrackPage() {
    return model.getSelected() != null;
  }

  private String youtubeMusicQuery() {
    final Album album = model.getSelected();
    return album == null ? title.getText() : album.getTitle() + " " + album.getArtist();
  }

  private void updateControls() {
    final boolean busy = isBusy();
    final AlbumViewModel.Status status = model.getStatus();
    youtubeMusic.setVisible(!busy && (status == AlbumViewModel.Status.SEARCH_ERROR
        || status == AlbumViewModel.Status.TRACK_ERROR
        || (status == AlbumViewModel.Status.ALBUMS && albums.isEmpty())));
    back.setVisible(isTrackPage());
    open.setEnabled(!busy && model.getStatus() == AlbumViewModel.Status.ALBUMS
        && albumList.getSelectedValue() != null);
    add.setEnabled(!busy && model.getStatus() == AlbumViewModel.Status.TRACKS
        && trackList.getSelectedValue() != null);
    switch (status) {
      case SEARCHING:
        message.setText("Searching MusicBrainz albums...");
        break;
      case ALBUMS:
        message.setText(albums.isEmpty() ? "No albums found."
            : albums.size() == 1 ? "1 album found." : albums.size() + " albums found.");
        break;
      case LOADING_TRACKS:
        message.setText("Loading tracks for " + model.getSelected().getTitle() + "...");
        break;
      case TRACKS:
        message.setText(model.getSelected().getTitle() + " · " + tracks.size() + " available tracks");
        break;
      case SEARCH_ERROR:
        message.setText(model.getError() + " Press Enter to retry.");
        break;
      case TRACK_ERROR:
        message.setText(model.getError());
        break;
      default:
        message.setText(busy || liveSearch.isPending() ? "Searching MusicBrainz albums..."
            : "Enter an album title.");
        break;
    }
  }

  private static final class AlbumRow extends JPanel implements ListCellRenderer<Album> {
    private final JLabel cover = new JLabel();
    private final JLabel name = LibraryStyle.label("", 13, Font.PLAIN, LibraryStyle.TEXT);
    private final JLabel artist = LibraryStyle.label("", 11, Font.PLAIN, LibraryStyle.MUTED);
    private final CoverArtwork artwork;

    AlbumRow(CoverArtwork artwork) {
      super(new BorderLayout(8, 0));
      this.artwork = artwork;
      setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
      add(cover, BorderLayout.WEST);
      final JPanel details = new JPanel(new GridLayout(2, 1));
      details.setOpaque(false);
      details.add(name);
      details.add(artist);
      add(details, BorderLayout.CENTER);
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends Album> list, Album album,
        int index, boolean selected, boolean focused) {
      setBackground(selected ? LibraryStyle.SELECTED : LibraryStyle.SURFACE);
      cover.setIcon(artwork.icon(album.getArtwork(), 42));
      name.setText(album.getTitle());
      artist.setText(LibraryStyle.artistAndYear(album.getArtist(), album.getReleaseDate()));
      setToolTipText(album.getTitle() + " · " + artist.getText());
      return this;
    }
  }

  private static final class TrackRow extends JPanel implements ListCellRenderer<Song> {
    private final JLabel name = LibraryStyle.label("", 13, Font.PLAIN, LibraryStyle.TEXT);
    private final JLabel details = LibraryStyle.label("", 11, Font.PLAIN, LibraryStyle.MUTED);

    TrackRow() {
      super(new GridLayout(2, 1));
      setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
      add(name);
      add(details);
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends Song> list, Song song,
        int index, boolean selected, boolean focused) {
      setBackground(selected ? LibraryStyle.SELECTED : LibraryStyle.SURFACE);
      name.setText((index + 1) + ". " + song.getTitle());
      details.setText(LibraryStyle.artistAndYear(song.getArtist(), song.getReleaseYear()) + " · "
          + SongRow.formatDuration(song.getDurationSeconds()));
      return this;
    }
  }
}
