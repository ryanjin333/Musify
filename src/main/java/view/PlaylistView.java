package view;

import interface_adapter.playlist.PlaylistController;
import interface_adapter.playlist.PlaylistViewModel;
import interface_adapter.playlist.PlaylistViewModel.Entry;

import javax.swing.*;
import java.awt.*;

import static view.LibraryStyle.*;

public class PlaylistView extends JPanel {
    private final PlaylistController controller;
    private final PlaylistViewModel viewModel;
    private final DefaultListModel<Entry> playlists = new DefaultListModel<>();
    private final DefaultListModel<String> tracks = new DefaultListModel<>();
    private final JList<Entry> playlistList = new JList<>(playlists);
    private final JList<String> trackList = new JList<>(tracks);
    private final JButton playlistMenu = button("⋯", SELECTED, TEXT);
    private final JLabel playlistName = label("", 34, Font.PLAIN, TEXT);
    private final JLabel trackCount = label("", 13, Font.PLAIN, MUTED);
    private final JLabel emptyTracks = label("", 14, Font.PLAIN, MUTED);
    private final JPanel trackContent = new JPanel(new CardLayout());
    private final JPanel accountSlot = new JPanel(new BorderLayout());
    private String username;

    public PlaylistView(PlaylistController controller, PlaylistViewModel viewModel) {
        super(new BorderLayout(12, 0));
        this.controller = controller;
        this.viewModel = viewModel;

        setPreferredSize(new Dimension(860, 490));
        setBackground(CANVAS);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        add(buildSidebar(), BorderLayout.WEST);
        add(buildTrackPane(), BorderLayout.CENTER);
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

    private JPanel buildSidebar() {
        final JPanel sidebar = panel(new BorderLayout(0, 24), SIDEBAR);
        sidebar.setBorder(BorderFactory.createEmptyBorder(24, 18, 20, 18));
        sidebar.setPreferredSize(new Dimension(236, 0));

        final JPanel header = new JPanel(new BorderLayout(0, 16));
        header.setOpaque(false);
        header.add(label("Your playlists", 13, Font.BOLD, SIDEBAR_TEXT), BorderLayout.NORTH);
        final JButton create = button("New playlist", SELECTED, SIDEBAR_TEXT);
        create.setFont(create.getFont().deriveFont(Font.PLAIN, 12f));
        create.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        create.addActionListener(event -> {
            final String name = JOptionPane.showInputDialog(this, "Playlist name");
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
        sidebar.add(scroll(playlistList), BorderLayout.CENTER);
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

        final JPopupMenu options = popupMenu();
        final JMenuItem rename = menuItem("Rename");
        rename.addActionListener(event -> renameSelected());
        final JMenuItem delete = menuItem("Delete playlist");
        delete.addActionListener(event -> deleteSelected());
        options.add(rename);
        options.add(delete);
        playlistMenu.addActionListener(event -> options.show(playlistMenu,
                playlistMenu.getWidth() - options.getPreferredSize().width,
                playlistMenu.getHeight() + POPUP_GAP));
        pane.add(heading, BorderLayout.NORTH);

        final JPanel songs = new JPanel(new BorderLayout());
        songs.setOpaque(false);
        final JLabel title = label("Tracks", 13, Font.BOLD, MUTED);
        title.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, LINE),
                BorderFactory.createEmptyBorder(0, 12, 10, 12)));
        songs.add(title, BorderLayout.NORTH);

        trackList.setBackground(SURFACE);
        trackList.setForeground(TEXT);
        trackList.setSelectionBackground(SELECTED);
        trackList.setSelectionForeground(TEXT);
        trackList.setFixedCellHeight(50);
        trackList.setCellRenderer(new ListRow() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focused) {
                super.getListCellRendererComponent(list, value, index, selected, focused);
                setText((index + 1) + "    " + value);
                setFont(getFont().deriveFont(14f));
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, LINE),
                        BorderFactory.createEmptyBorder(0, 12, 0, 12)));
                return this;
            }
        });

        trackContent.setBackground(SURFACE);
        emptyTracks.setBorder(BorderFactory.createEmptyBorder(16, 12, 0, 12));
        emptyTracks.setVerticalAlignment(SwingConstants.TOP);
        trackContent.add(scroll(trackList), "tracks");
        trackContent.add(emptyTracks, "empty");
        songs.add(trackContent, BorderLayout.CENTER);
        pane.add(songs, BorderLayout.CENTER);
        return pane;
    }

    private JScrollPane scroll(JList<?> list) {
        final JScrollPane scrollPane = new JScrollPane(list);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getViewport().setBackground(list.getBackground());
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        return scrollPane;
    }

    public void setAccountControl(JButton account) {
        accountSlot.add(account, BorderLayout.CENTER);
    }

    public void loadPlaylists(String username) {
        this.username = username;
        controller.load(username);
    }

    private void refreshPlaylists() {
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
        showSelectedTracks();
    }

    private void showSelectedTracks() {
        final Entry selected = playlistList.getSelectedValue();
        playlistMenu.setEnabled(selected != null);
        tracks.clear();
        if (selected == null) {
            playlistName.setText("Playlists");
            trackCount.setText("");
            emptyTracks.setText("Create a playlist to get started.");
        }
        else {
            playlistName.setText(selected.getName());
            selected.getTracks().forEach(tracks::addElement);
            final int count = tracks.size();
            trackCount.setText(count + (count == 1 ? " track" : " tracks"));
            emptyTracks.setText("This playlist is empty.");
        }
        final CardLayout layout = (CardLayout) trackContent.getLayout();
        layout.show(trackContent, tracks.isEmpty() ? "empty" : "tracks");
    }

    private void renameSelected() {
        final Entry selected = playlistList.getSelectedValue();
        if (selected == null) {
            return;
        }
        final String name = JOptionPane.showInputDialog(this, "Playlist name", selected.getName());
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
