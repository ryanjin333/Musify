package view;

import entity.Song;
import interface_adapter.album.AlbumController;
import interface_adapter.album.AlbumViewModel;
import interface_adapter.playlist.PlaylistController;
import interface_adapter.playlist.PlaylistViewModel;
import interface_adapter.playlist.PlaylistViewModel.Entry;
import interface_adapter.search.SearchController;
import interface_adapter.search.SearchViewModel;
import interface_adapter.shuffle.ShuffleController;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.List;

import static view.LibraryStyle.*;

public class PlaylistView extends JPanel {
    private static final int SIDEBAR_WIDTH = 256;
    private static final int PICKER_WIDTH = 320;
    private final PlaylistController controller;
    private final ShuffleController shuffleController;
    private final PlaylistViewModel viewModel;
    private final DefaultListModel<Entry> playlists = new DefaultListModel<>();
    private final CoverArtwork artwork = new CoverArtwork(this::refreshArtwork);
    private final PlaybackBar player = new PlaybackBar(artwork);
    private final JPanel picker = new JPanel(new BorderLayout(0, 4));
    private final MusicSearchPanel searchPanel;
    private final AlbumSearchPanel albumPanel;
    private final JPanel library = new JPanel(new BorderLayout(12, 0));
    private final JButton addSong = button("Add song", SELECTED, TEXT);
    private final JButton shuffle = button("Shuffle", SELECTED, TEXT);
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
                        PlaylistViewModel viewModel, List<Song> sampleSongs,
                        SearchController searchController, SearchViewModel searchViewModel,
                        AlbumController albumController, AlbumViewModel albumViewModel) {
        super(new BorderLayout(0, 6));
        this.controller = controller;
        this.shuffleController = shuffleController;
        this.viewModel = viewModel;
        searchPanel = new MusicSearchPanel(searchController, searchViewModel, artwork,
                this::addSelectedSong, () -> showPicker(false));
        albumPanel = new AlbumSearchPanel(albumController, albumViewModel, artwork,
                this::addSelectedSong, () -> showPicker(false));
        final SampleSongPicker suggestions = new SampleSongPicker(
                sampleSongs, artwork, this::addSelectedSong, () -> showPicker(false));
        buildPicker(suggestions);
        picker.setPreferredSize(new Dimension(PICKER_WIDTH, 0));

        setPreferredSize(new Dimension(1240, 700));
        setBackground(CANVAS);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 0, 12));
        library.setOpaque(false);
        library.add(buildSidebar(), BorderLayout.WEST);
        library.add(buildTrackPane(), BorderLayout.CENTER);
        library.add(picker, BorderLayout.EAST);
        picker.setVisible(false);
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
            }
            else if ("error".equals(event.getPropertyName())) {
                JOptionPane.showMessageDialog(this, viewModel.getError());
            }
        });
        showSelectedTracks();
    }

    private void buildPicker(SampleSongPicker suggestions) {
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
        tabs.add(local);
        tabs.add(online);
        tabs.add(albums);
        picker.setOpaque(false);
        picker.add(tabs, BorderLayout.NORTH);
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
            final String name = JOptionPane.showInputDialog(this, "Playlist name", "New playlist", JOptionPane.PLAIN_MESSAGE);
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
        shuffle.setToolTipText("Randomize and save playlist order");
        shuffle.getAccessibleContext().setAccessibleName("Shuffle playlist");
        songActions.add(shuffle);
        heading.add(songActions, BorderLayout.SOUTH);
        addSong.addActionListener(event -> showPicker(!picker.isVisible()));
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

    public void loadPlaylists(String username) {
        if (!username.equals(this.username)) {
            showPicker(false);
        }
        this.username = username;
        controller.load(username);
    }

    private void refreshPlaylists() {
        final boolean suggestionsOpen = picker.isVisible();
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
        showPicker(suggestionsOpen && playlistList.getSelectedValue() != null);
    }

    private void showSelectedTracks() {
        final Entry selected = playlistList.getSelectedValue();
        playlistMenu.setEnabled(selected != null);
        addSong.setEnabled(selected != null);
        shuffle.setEnabled(selected != null && selected.getTracks().size() >= 2);
        if (selected == null) {
            showPicker(false);
        }
        tracks.clear();
        if (selected == null) {
            playlistName.setText("Playlists");
            trackCount.setText("");
            emptyTracks.setText("Create some playlists to get started.");
        }
        else {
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
    }

    void clearSession() {
        username = null;
        player.clear();
        showPicker(false);
    }

    private void shuffleSelected() {
        final Entry selected = playlistList.getSelectedValue();
        if (selected != null && username != null) {
            shuffleController.shuffle(username, selected.getId());
        }
    }

    private void addSelectedSong(Song song) {
        final Entry playlist = playlistList.getSelectedValue();
        if (playlist != null && song != null && username != null) {
            controller.addSong(username, playlist.getId(), song);
        }
    }

    private void showPicker(boolean visible) {
        if (!visible && picker.isVisible()) {
            searchPanel.resetSearch();
            albumPanel.resetSearch();
        }
        picker.setVisible(visible);
        library.revalidate();
        library.repaint();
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
                }
                else if (event.getClickCount() == 2) {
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
        if (index >= 0) {
            player.play(Collections.list(tracks.elements()), index);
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
        final String name = (String) JOptionPane.showInputDialog(this, "Playlist name", "Rename playlist",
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
