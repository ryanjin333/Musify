package view;

import static view.LibraryStyle.*;

import entity.Song;
import interface_adapter.album.AlbumController;
import interface_adapter.album.AlbumViewModel;
import interface_adapter.playlist.PlaylistController;
import interface_adapter.playlist.PlaylistViewModel.Entry;
import interface_adapter.playlist.PlaylistViewModel;
import interface_adapter.search.SearchController;
import interface_adapter.search.SearchViewModel;
import interface_adapter.shuffle.ShuffleController;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.swing.*;
import use_case.spotify.SpotifyConnection;
import use_case.spotify.SpotifyPlayback;
import use_case.suggestion.SuggestedSongsInteractor;

public class PlaylistView extends JPanel {
  private static final int SIDEBAR_WIDTH = 256;
  private static final int PICKER_WIDTH = 320;
  private final PlaylistController controller;
  private final PlaylistViewModel viewModel;
  private final DefaultListModel<Entry> playlists = new DefaultListModel<>();
  private final CoverArtwork artwork = new CoverArtwork(this::refreshArtwork);
  private final PlaybackBar player;
  private final SpotifyPlaybackPanel spotifyPlayer;
  private final SpotifyConnectButton spotifyAccount;
  private final CardLayout rightCards = new CardLayout();
  private final JPanel rightPanel = new JPanel(rightCards);
  private final Set<UUID> shuffledPlaylists = new HashSet<>();
  private UUID playingPlaylistId;
  private final JPanel picker = panel(new BorderLayout(0, 4), SURFACE);
  private final MusicSearchPanel searchPanel;
  private final AlbumSearchPanel albumPanel;
  private final SuggestedSongPicker suggestions;
  private final JPanel library = new JPanel(new BorderLayout(12, 0));
  private final JButton addSong = button("Add song", SELECTED, TEXT);
  private final JButton shuffle = button("Shuffle: Off", SELECTED, TEXT);
  private final DefaultListModel<Song> tracks = new DefaultListModel<>();
  private final JList<Entry> playlistList = new JList<>(playlists);
  private final JList<Song> trackList = new JList<>(tracks);
  private final JButton playlistMenu = button("⋯", SELECTED, TEXT);
  private final JLabel playlistName = label("", 34, Font.PLAIN, TEXT);
  private final JLabel trackCount = label("", 13, Font.PLAIN, MUTED);
  private final JLabel emptyTracks = label("", 14, Font.PLAIN, MUTED);
  private final LibraryScrollPane trackScroll = new LibraryScrollPane(trackList);
  private final JPanel accountSlot = new JPanel(new BorderLayout());
  private String username;

  public PlaylistView(PlaylistController controller, ShuffleController shuffleController,
            PlaylistViewModel viewModel, SuggestedSongsInteractor suggestedSongs,
            SearchController searchController, SearchViewModel searchViewModel,
            AlbumController albumController, AlbumViewModel albumViewModel) {
    this(controller, shuffleController, viewModel, suggestedSongs, searchController, searchViewModel,
        albumController, albumViewModel, null, null, "");
  }

  public PlaylistView(PlaylistController controller, ShuffleController shuffleController,
            PlaylistViewModel viewModel, SuggestedSongsInteractor suggestedSongs,
            SearchController searchController, SearchViewModel searchViewModel,
            AlbumController albumController, AlbumViewModel albumViewModel,
            SpotifyConnection spotifyConnection, SpotifyPlayback playback, String spotifyClientId) {
    super(new BorderLayout(0, 6));
    this.controller = controller;
    this.player = new PlaybackBar(artwork, shuffleController, this::setPlayingShuffle);
    spotifyPlayer = playback == null ? null : new SpotifyPlaybackPanel(player, playback);
    spotifyAccount = spotifyConnection == null ? null
        : new SpotifyConnectButton(this, spotifyConnection, spotifyClientId, this::spotifyAccountChanged);
    this.viewModel = viewModel;
    searchPanel = new MusicSearchPanel(searchController, searchViewModel, artwork,
        this::addSelectedSong);
    albumPanel = new AlbumSearchPanel(albumController, albumViewModel, artwork,
        this::addSelectedSong);
    suggestions = new SuggestedSongPicker(suggestedSongs, artwork, this::addSelectedSong);
    buildPicker();
    rightPanel.setPreferredSize(new Dimension(PICKER_WIDTH, 0));
    rightPanel.add(picker, "add");
    if (spotifyPlayer != null) {
      rightPanel.add(spotifyPlayer, "spotify");
    }

    setPreferredSize(new Dimension(1240, 700));
    setBackground(CANVAS);
    setBorder(BorderFactory.createEmptyBorder(12, 12, 0, 12));
    library.setOpaque(false);
    library.add(buildSidebar(), BorderLayout.WEST);
    library.add(buildTrackPane(), BorderLayout.CENTER);
    library.add(rightPanel, BorderLayout.EAST);
    rightPanel.setVisible(false);
    player.addPropertyChangeListener("currentSong", event -> {
      if (spotifyPlayer != null && event.getNewValue() != null) {
        spotifyPlayer.playCurrent();
      }
    });
    add(library, BorderLayout.CENTER);
    add(player, BorderLayout.SOUTH);
    playlistList.addListSelectionListener(event -> {
      if (!event.getValueIsAdjusting()) {
        showSelectedTracks();
      }
    });

    viewModel.addListener(event -> {
      if ("playlists".equals(event.getPropertyName())) {
        refreshPlaylists();
      } else if ("error".equals(event.getPropertyName())) {
        JOptionPane.showMessageDialog(this, viewModel.getError());
      }
    });
    showSelectedTracks();
  }

  private void buildPicker() {
    final CardLayout modes = new CardLayout();
    final JPanel cards = new JPanel(modes);
    cards.setOpaque(false);
    cards.add(suggestions, "suggestions");
    cards.add(searchPanel, "search");
    cards.add(albumPanel, "albums");

    final JPanel tabs = new JPanel(new GridLayout(1, 3, 6, 0));
    tabs.setOpaque(false);
    final JButton local = button("Suggested", SELECTED, TEXT);
    final JButton online = button("Songs", CANVAS, TEXT);
    final JButton albums = button("Albums", CANVAS, TEXT);
    local.addActionListener(event -> {
      modes.show(cards, "suggestions");
      refreshSuggestions();
      local.setBackground(SELECTED);
      online.setBackground(CANVAS);
      albums.setBackground(CANVAS);
    });
    online.addActionListener(event -> {
      modes.show(cards, "search");
      local.setBackground(CANVAS);
      online.setBackground(SELECTED);
      albums.setBackground(CANVAS);
    });
    albums.addActionListener(event -> {
      modes.show(cards, "albums");
      local.setBackground(CANVAS);
      online.setBackground(CANVAS);
      albums.setBackground(SELECTED);
    });
    for (JButton tab : new JButton[] {local, online, albums}) {
      tab.setBorder(BorderFactory.createEmptyBorder(8, 4, 8, 4));
      tabs.add(tab);
    }

    final JButton dismiss = button("×", SELECTED, TEXT);
    final int tabHeight = tabs.getPreferredSize().height;
    dismiss.setPreferredSize(new Dimension(tabHeight, tabHeight));
    dismiss.setBorder(BorderFactory.createEmptyBorder());
    dismiss.setToolTipText("Close Add Songs");
    dismiss.getAccessibleContext().setAccessibleName("Close Add Songs");
    dismiss.addActionListener(event -> showPicker(false));
    final JPanel header = new JPanel(new BorderLayout(6, 0));
    header.setOpaque(false);
    header.add(tabs, BorderLayout.CENTER);
    header.add(dismiss, BorderLayout.EAST);

    picker.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
    picker.add(header, BorderLayout.NORTH);
    picker.add(cards, BorderLayout.CENTER);
  }

  private JPanel buildSidebar() {
    final JPanel sidebar = panel(new BorderLayout(0, 24), SIDEBAR);
    sidebar.setBorder(BorderFactory.createEmptyBorder(24, 18, 20, 18));
    sidebar.setPreferredSize(new Dimension(SIDEBAR_WIDTH, 0));

    final JPanel header = new JPanel(new BorderLayout(0, 16));
    header.setOpaque(false);
    header.add(label("Your playlists", 13, Font.BOLD, SIDEBAR_TEXT), BorderLayout.NORTH);
    final JButton create = button("New playlist", SELECTED, SIDEBAR_TEXT);
    create.setFont(create.getFont().deriveFont(Font.PLAIN, 12f));
    create.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
    create.addActionListener(event -> {
      final String name = JOptionPane.showInputDialog(this, "Playlist name", "New playlist",
          JOptionPane.PLAIN_MESSAGE);
      if (name != null) {
        controller.create(username, name);
      }
    });
    header.add(create, BorderLayout.CENTER);

    playlistList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    playlistList.setFixedCellHeight(36);
    playlistList.setBackground(SIDEBAR);
    playlistList.setForeground(SIDEBAR_TEXT);
    playlistList.setSelectionBackground(SELECTED);
    playlistList.setSelectionForeground(SIDEBAR_TEXT);
    playlistList.setCellRenderer(new ListRow() {
      @Override
      public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                              boolean selected, boolean focused) {
        super.getListCellRendererComponent(list, value, index, selected, focused);
        setFont(getFont().deriveFont(Font.PLAIN, 12f));
        setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
        return this;
      }
    });

    sidebar.add(header, BorderLayout.NORTH);
    sidebar.add(new LibraryScrollPane(playlistList), BorderLayout.CENTER);
    accountSlot.setOpaque(false);
    if (spotifyAccount != null) {
      accountSlot.setLayout(new BorderLayout(0, 8));
      accountSlot.add(spotifyAccount.component(), BorderLayout.NORTH);
    }
    sidebar.add(accountSlot, BorderLayout.SOUTH);
    return sidebar;
  }

  private JPanel buildTrackPane() {
    final JPanel pane = panel(new BorderLayout(0, 20), SURFACE);
    pane.setBorder(BorderFactory.createEmptyBorder(28, 32, 24, 32));

    final JPanel heading = new JPanel(new BorderLayout(0, 8));
    heading.setOpaque(false);
    final JPanel titleRow = new JPanel(new BorderLayout(12, 0));
    titleRow.setOpaque(false);
    titleRow.add(playlistName, BorderLayout.CENTER);

    playlistMenu.setFont(playlistMenu.getFont().deriveFont(15f));
    playlistMenu.setToolTipText("Playlist options");
    playlistMenu.getAccessibleContext().setAccessibleName("Playlist options");
    final JPanel menuSlot = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
    menuSlot.setOpaque(false);
    menuSlot.add(playlistMenu);
    titleRow.add(menuSlot, BorderLayout.EAST);
    heading.add(titleRow, BorderLayout.NORTH);
    heading.add(trackCount, BorderLayout.CENTER);
    final JPanel songActions = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
    songActions.setOpaque(false);
    addSong.setFont(addSong.getFont().deriveFont(Font.PLAIN, 12f));
    addSong.setBorder(BorderFactory.createEmptyBorder(5, 9, 5, 9));
    songActions.add(addSong);
    shuffle.setFont(shuffle.getFont().deriveFont(Font.PLAIN, 12f));
    shuffle.setBorder(BorderFactory.createEmptyBorder(5, 9, 5, 9));
    shuffle.setToolTipText("Toggle randomized playback without changing playlist order");
    shuffle.getAccessibleContext().setAccessibleName("Shuffle playlist");
    songActions.add(shuffle);
    heading.add(songActions, BorderLayout.SOUTH);
    addSong.addActionListener(event -> showPicker(!isPickerOpen()));
    shuffle.addActionListener(event -> shuffleSelected());

    final JPopupMenu options = popupMenu();
    final JMenuItem rename = menuItem("Rename");
    rename.addActionListener(event -> renameSelected());
    final JMenuItem delete = menuItem("Delete playlist");
    delete.addActionListener(event -> deleteSelected());
    options.add(rename);
    options.add(delete);
    final PopupToggle playlistOptions = new PopupToggle(playlistMenu, options);
    playlistMenu.addActionListener(event -> playlistOptions.toggle(
        new Rectangle(0, 0, playlistMenu.getWidth(), playlistMenu.getHeight()),
        playlistMenu.getWidth() - options.getPreferredSize().width,
        playlistMenu.getHeight() + POPUP_GAP));
    pane.add(heading, BorderLayout.NORTH);

    final JPanel columns = new JPanel(new BorderLayout());
    columns.setOpaque(false);
    columns.setBorder(BorderFactory.createEmptyBorder(0, 0, 9, 0));
    columns.add(SongRow.header(), BorderLayout.NORTH);
    trackScroll.setColumnHeaderView(columns);
    trackScroll.getColumnHeader().setBackground(SURFACE);
    trackScroll.getViewport().setBackground(SURFACE);
    trackList.setBackground(SURFACE);
    trackList.setFixedCellHeight(SongRow.HEIGHT);
    trackList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    trackList.setCellRenderer(new SongRow(artwork));
    installSongMenu();

    emptyTracks.setBorder(BorderFactory.createEmptyBorder(7, 12, 0, 12));
    emptyTracks.setVerticalAlignment(SwingConstants.TOP);
    pane.add(trackScroll, BorderLayout.CENTER);
    return pane;
  }

  public void setAccountControl(JButton account) {
    accountSlot.add(account, BorderLayout.CENTER);
  }

  void setSpotifyDisconnectControl(JMenuItem disconnect) {
    if (spotifyAccount != null) {
      spotifyAccount.setDisconnectControl(disconnect);
    }
  }

  public void loadPlaylists(String username) {
    if (!username.equals(this.username)) {
      resetPlayback();
      showPicker(false);
    }
    this.username = username;
    controller.load(username);
  }

  private void refreshPlaylists() {
    final boolean suggestionsOpen = isPickerOpen();
    playlistList.getSelectionModel().setValueIsAdjusting(true);
    playlists.clear();
    int selectedIndex = -1;
    for (Entry entry : viewModel.getEntries()) {
      if (entry.getId().equals(viewModel.getSelectedId())) {
        selectedIndex = playlists.size();
      }
      playlists.addElement(entry);
    }
    if (!playlists.isEmpty()) {
      playlistList.setSelectedIndex(selectedIndex < 0 ? 0 : selectedIndex);
    }
    playlistList.getSelectionModel().setValueIsAdjusting(false);
    showSelectedTracks();
    if (suggestionsOpen) {
      showPicker(playlistList.getSelectedValue() != null);
    }
  }

  private void showSelectedTracks() {
    final Entry selected = playlistList.getSelectedValue();
    playlistMenu.setEnabled(selected != null);
    addSong.setEnabled(selected != null);
    updateShuffleButton(selected);
    if (selected == null) {
      showPicker(false);
    }
    tracks.clear();
    if (selected == null) {
      playlistName.setText("Playlists");
      trackCount.setText("");
      emptyTracks.setText("Create some playlists to get started.");
    } else {
      playlistName.setText(selected.getName());
      selected.getTracks().forEach(tracks::addElement);
      final int count = tracks.size();
      trackCount.setText(count + (count == 1 ? " track" : " tracks"));
      emptyTracks.setText("This playlist is empty.");
    }
    final Component content = tracks.isEmpty() ? emptyTracks : trackList;
    if (trackScroll.getViewport().getView() != content) {
      trackScroll.setViewportView(content);
    }
    refreshSuggestions();
  }

  void clearSession() {
    username = null;
    resetPlayback();
    updateShuffleButton(null);
    showPicker(false);
  }

  private void resetPlayback() {
    showPicker(false);
    rightPanel.setVisible(false);
    player.clear();
    if (spotifyPlayer != null) {
      spotifyPlayer.close();
      spotifyAccount.disconnect();
    }
    shuffledPlaylists.clear();
    playingPlaylistId = null;
  }

  private void spotifyAccountChanged() {
    player.clear();
    spotifyPlayer.close();
    suggestions.clear();
    refreshSuggestions();
  }

  private void updateShuffleButton(Entry selected) {
    final boolean enabled = selected != null && shuffledPlaylists.contains(selected.getId());
    shuffle.setEnabled(username != null && selected != null
        && (enabled || selected.getTracks().size() >= 2));
    shuffle.setText(enabled ? "Shuffle: On" : "Shuffle: Off");
    shuffle.setBackground(enabled ? TEXT : SELECTED);
    shuffle.setForeground(enabled ? CANVAS : TEXT);
  }

  private void setPlayingShuffle(boolean enabled) {
    if (playingPlaylistId != null && username != null) {
      if (enabled) {
        shuffledPlaylists.add(playingPlaylistId);
      } else {
        shuffledPlaylists.remove(playingPlaylistId);
      }
      updateShuffleButton(playlistList.getSelectedValue());
    }
  }

  private void shuffleSelected() {
    final Entry selected = playlistList.getSelectedValue();
    if (selected == null || username == null || !shuffle.isEnabled()) {
      return;
    }
    final UUID id = selected.getId();
    final boolean enabled = !shuffledPlaylists.remove(id);
    if (enabled) {
      shuffledPlaylists.add(id);
    }
    if (id.equals(playingPlaylistId)) {
      player.setShuffleEnabled(enabled);
    }
    updateShuffleButton(selected);
  }

  private void addSelectedSong(Song song) {
    final Entry playlist = playlistList.getSelectedValue();
    if (playlist != null && song != null && username != null) {
      controller.addSong(username, playlist.getId(), song);
    }
  }

  private boolean isPickerOpen() {
    return rightPanel.isVisible() && picker.isVisible();
  }

  private void showPicker(boolean visible) {
    if (!visible && isPickerOpen()) {
      searchPanel.resetSearch();
      albumPanel.resetSearch();
      suggestions.clear();
    }
    if (visible) {
      rightCards.show(rightPanel, "add");
      rightPanel.setVisible(true);
    } else if (isPickerOpen()) {
      rightPanel.setVisible(false);
    }
    refreshSuggestions();
    library.revalidate();
    library.repaint();
  }

  private void refreshSuggestions() {
    final Entry selected = playlistList.getSelectedValue();
    if (isPickerOpen() && suggestions.isVisible() && selected != null) {
      suggestions.showPlaylist(selected.getId(), selected.getTracks());
    }
  }

  private void refreshArtwork() {
    trackList.repaint();
    picker.repaint();
    player.refreshArtwork();
  }

  private void installSongMenu() {
    final JPopupMenu options = popupMenu();
    final JMenuItem play = menuItem("Play");
    final JMenuItem delete = menuItem("Delete");
    play.addActionListener(event -> playTrack(trackList.getSelectedIndex()));
    delete.addActionListener(event -> {
      final Entry playlist = playlistList.getSelectedValue();
      final Song song = trackList.getSelectedValue();
      if (playlist != null && song != null) {
        controller.removeSong(username, playlist.getId(), song.getId());
      }
    });
    options.add(play);
    options.add(delete);

    final PopupToggle songOptions = new PopupToggle(trackList, options);
    trackList.addMouseListener(new MouseAdapter() {
      @Override
      public void mouseClicked(MouseEvent event) {
        final int index = trackList.locationToIndex(event.getPoint());
        final Rectangle row = trackList.getCellBounds(index, index);
        if (!SwingUtilities.isLeftMouseButton(event) || row == null || !row.contains(event.getPoint())) {
          return;
        }
        if (event.getX() >= row.x + row.width - SongRow.MENU_WIDTH - 12) {
          trackList.setSelectedIndex(index);
          showSongMenu(options, songOptions);
        } else if (event.getClickCount() == 2) {
          playTrack(index);
        }
      }
    });

    trackList.getInputMap().put(KeyStroke.getKeyStroke("shift F10"), "songOptions");
    trackList.getActionMap().put("songOptions", new AbstractAction() {
      @Override
      public void actionPerformed(java.awt.event.ActionEvent event) {
        showSongMenu(options, songOptions);
      }
    });
  }

  private void playTrack(int index) {
    final Entry selected = playlistList.getSelectedValue();
    if (selected != null && index >= 0 && index < tracks.size()) {
      showPicker(false);
      if (spotifyPlayer != null) {
        rightCards.show(rightPanel, "spotify");
        rightPanel.setVisible(true);
      }
      library.revalidate();
      library.repaint();
      playingPlaylistId = selected.getId();
      player.play(Collections.list(tracks.elements()), index,
          shuffledPlaylists.contains(playingPlaylistId));
    }
  }

  private void showSongMenu(JPopupMenu options, PopupToggle songOptions) {
    final int index = trackList.getSelectedIndex();
    final Rectangle row = trackList.getCellBounds(index, index);
    if (row != null) {
      final Rectangle trigger = new Rectangle(row.x + row.width - SongRow.MENU_WIDTH - 12,
          row.y, SongRow.MENU_WIDTH + 12, row.height);
      songOptions.toggle(trigger, row.x + row.width - options.getPreferredSize().width - 12,
          row.y + row.height + POPUP_GAP);
    }
  }

  private void renameSelected() {
    final Entry selected = playlistList.getSelectedValue();
    if (selected == null) {
      return;
    }
    final String name = (String) JOptionPane.showInputDialog(this, "Playlist name",
        "Rename playlist",
        JOptionPane.PLAIN_MESSAGE, null, null, selected.getName());
    if (name != null) {
      controller.rename(username, selected.getId(), name);
    }
  }

  private void deleteSelected() {
    final Entry selected = playlistList.getSelectedValue();
    if (selected == null) {
      return;
    }
    final int answer = JOptionPane.showConfirmDialog(this, "Delete “" + selected.getName() + "”?",
        "Delete Playlist", JOptionPane.OK_CANCEL_OPTION);
    if (answer == JOptionPane.OK_OPTION) {
      controller.delete(username, selected.getId());
    }
  }
}
