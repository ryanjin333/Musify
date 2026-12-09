package view;

import static view.LibraryStyle.*;

import entity.Song;
import java.awt.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import use_case.suggestion.SuggestedSongsInteractor;

final class SuggestedSongPicker extends JPanel {
  private final DefaultListModel<Song> results = new DefaultListModel<>();
  private final JList<Song> songs = new JList<>(results);
  private final JTextField query = searchField("Search suggested songs");
  private final JLabel status = label("", 12, Font.PLAIN, MUTED);
  private final SuggestedSongsInteractor interactor;
  private List<Song> catalog = Collections.emptyList();
  private List<Song> playlistTracks = Collections.emptyList();
  private List<String> trackIds = Collections.emptyList();
  private UUID playlistId;
  private long revision;
  private SwingWorker<SuggestedSongsInteractor.Result, Void> worker;

  SuggestedSongPicker(SuggestedSongsInteractor interactor, CoverArtwork artwork,
      Consumer<Song> addSong) {
    super(new BorderLayout(0, 12));
    this.interactor = interactor;
    setOpaque(false);
    setBorder(BorderFactory.createEmptyBorder(16, 14, 14, 14));

    final JPanel header = new JPanel(new BorderLayout(0, 8));
    header.setOpaque(false);
    header.add(label("Suggested songs", 14, Font.BOLD, TEXT), BorderLayout.NORTH);
    header.add(query, BorderLayout.CENTER);
    header.add(status, BorderLayout.SOUTH);
    add(header, BorderLayout.NORTH);

    songs.setBackground(SURFACE);
    songs.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    songs.setFixedCellHeight(48);
    songs.setCellRenderer(new SuggestionRow(artwork));
    add(new LibraryScrollPane(songs), BorderLayout.CENTER);

    final JButton add = button("Add to playlist", SELECTED, TEXT);
    add.setEnabled(false);
    songs.addListSelectionListener(event -> add.setEnabled(songs.getSelectedValue() != null));
    add.addActionListener(event -> addSong.accept(songs.getSelectedValue()));
    add(add, BorderLayout.SOUTH);

    query.getDocument().addDocumentListener(new DocumentListener() {
      @Override
      public void insertUpdate(DocumentEvent event) {
        filter();
      }

      @Override
      public void removeUpdate(DocumentEvent event) {
        filter();
      }

      @Override
      public void changedUpdate(DocumentEvent event) {
        filter();
      }
    });
  }

  void showPlaylist(UUID id, List<Song> tracks) {
    final List<String> ids = tracks.stream().map(Song::getId).sorted()
        .collect(Collectors.toList());
    if (id.equals(playlistId) && ids.equals(trackIds)) {
      return;
    }
    if (!id.equals(playlistId)) {
      query.setText("");
    }
    playlistId = id;
    playlistTracks = new ArrayList<>(tracks);
    trackIds = ids;
    revision++;
    catalog = Collections.emptyList();
    filter();
    status.setText("Loading suggestions…");
    loadIfIdle();
  }

  void clear() {
    playlistId = null;
    playlistTracks = Collections.emptyList();
    trackIds = Collections.emptyList();
    revision++;
    catalog = Collections.emptyList();
    query.setText("");
    filter();
    status.setText("");
  }

  private void loadIfIdle() {
    if (worker != null || playlistId == null) {
      return;
    }
    final long requestedRevision = revision;
    final List<Song> tracks = playlistTracks;
    worker = new SwingWorker<SuggestedSongsInteractor.Result, Void>() {
      @Override
      protected SuggestedSongsInteractor.Result doInBackground() {
        return interactor.suggest(tracks);
      }

      @Override
      protected void done() {
        worker = null;
        if (requestedRevision != revision) {
          loadIfIdle();
          return;
        }
        try {
          final SuggestedSongsInteractor.Result result = get();
          catalog = result.getSongs();
          status.setText(catalog.isEmpty() ? "Suggestions unavailable."
              : result.isRelated() ? "Based on this playlist" : "Your recent top tracks");
          filter();
        } catch (InterruptedException exception) {
          Thread.currentThread().interrupt();
          status.setText("Suggestions unavailable.");
        } catch (ExecutionException exception) {
          status.setText("Suggestions unavailable.");
        }
      }
    };
    worker.execute();
  }

  @Override
  protected void paintComponent(Graphics graphics) {
    fillRounded(graphics, getWidth(), getHeight(), SURFACE);
    super.paintComponent(graphics);
  }

  private void filter() {
    final String text = query.getText().trim().toLowerCase(Locale.ROOT);
    results.clear();
    for (Song song : catalog) {
      final String metadata = song.getTitle() + " " + song.getArtist();
      if (metadata.toLowerCase(Locale.ROOT).contains(text)) {
        results.addElement(song);
      }
    }
  }

  private static final class SuggestionRow extends JPanel implements ListCellRenderer<Song> {
    private final JLabel title = label("", 13, Font.PLAIN, TEXT);
    private final JLabel artist = label("", 11, Font.PLAIN, MUTED);

    private final JLabel cover = new JLabel();
    private final CoverArtwork artwork;

    SuggestionRow(CoverArtwork artwork) {
      super(new BorderLayout(9, 0));
      this.artwork = artwork;
      setOpaque(false);
      setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
      add(cover, BorderLayout.WEST);
      final JPanel metadata = new JPanel(new GridLayout(2, 1, 0, 2));
      metadata.setOpaque(false);
      metadata.add(title);
      metadata.add(artist);
      add(metadata, BorderLayout.CENTER);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      fillRounded(graphics, getWidth(), getHeight(), getBackground());
      super.paintComponent(graphics);
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends Song> list, Song song, int index,
                             boolean selected, boolean focused) {
      setBackground(selected ? SELECTED : list.getBackground());
      cover.setIcon(artwork.icon(song.getArtwork(), 34));
      title.setText(song.getTitle());
      artist.setText(song.getArtist());
      return this;
    }
  }
}
