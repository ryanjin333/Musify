package view;

import entity.Song;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static view.LibraryStyle.*;

final class SampleSongPicker extends JPanel {
    private final DefaultListModel<Song> results = new DefaultListModel<>();
    private final JList<Song> songs = new JList<>(results);
    private final JTextField query = new JTextField() {
        @Override
        protected void paintComponent(Graphics graphics) {
            fillRounded(graphics, getWidth(), getHeight(), CANVAS);
            super.paintComponent(graphics);
        }
    };

    SampleSongPicker(List<Song> catalog, CoverArtwork artwork, Consumer<Song> addSong, Runnable close) {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(16, 14, 14, 14));
        query.setOpaque(false);
        query.setPreferredSize(new Dimension(0, 30));
        query.setFont(query.getFont().deriveFont(13f));
        query.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        query.getAccessibleContext().setAccessibleName("Search suggested songs");

        final JPanel header = new JPanel(new BorderLayout(0, 8));
        header.setOpaque(false);
        final JPanel heading = new JPanel(new BorderLayout());
        heading.setOpaque(false);
        heading.add(label("Suggested songs", 14, Font.BOLD, TEXT), BorderLayout.CENTER);
        final JButton dismiss = button("×", SELECTED, TEXT);
        dismiss.setPreferredSize(new Dimension(24, 24));
        dismiss.setBorder(BorderFactory.createEmptyBorder());
        dismiss.getAccessibleContext().setAccessibleName("Close suggested songs");
        dismiss.addActionListener(event -> close.run());
        heading.add(dismiss, BorderLayout.EAST);
        header.add(heading, BorderLayout.NORTH);
        header.add(query, BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);

        songs.setBackground(SURFACE);
        songs.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        songs.setFixedCellHeight(48);
        songs.setCellRenderer(new SuggestionRow(artwork));
        final JScrollPane scroll = new JScrollPane(songs);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(scroll, BorderLayout.CENTER);

        final JButton add = button("Add to playlist", SELECTED, TEXT);
        add.setEnabled(false);
        songs.addListSelectionListener(event -> add.setEnabled(songs.getSelectedValue() != null));
        add.addActionListener(event -> addSong.accept(songs.getSelectedValue()));
        add(add, BorderLayout.SOUTH);

        query.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                filter(catalog);
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                filter(catalog);
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                filter(catalog);
            }
        });
        filter(catalog);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        fillRounded(graphics, getWidth(), getHeight(), SURFACE);
        super.paintComponent(graphics);
    }

    private void filter(List<Song> catalog) {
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
