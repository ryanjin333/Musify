package view;

import entity.Song;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static view.LibraryStyle.*;

final class SampleSongPicker extends JPanel {
    private final DefaultListModel<Song> results = new DefaultListModel<>();
    private final JList<Song> songs = new JList<>(results);
    private final JTextField query = new JTextField();
    private final JLabel empty = label("No matching songs", 13, Font.PLAIN, MUTED);
    private final JPanel resultPane = new JPanel(new CardLayout());

    SampleSongPicker(List<Song> catalog, Map<URI, ImageIcon> covers) {
        super(new BorderLayout(0, 12));
        setPreferredSize(new Dimension(600, 332));
        query.getAccessibleContext().setAccessibleName("Search sample songs");

        final JPanel search = new JPanel(new BorderLayout(0, 6));
        search.add(label("Search sample songs", 13, Font.PLAIN, TEXT), BorderLayout.NORTH);
        search.add(query, BorderLayout.CENTER);
        add(search, BorderLayout.NORTH);

        songs.setBackground(SURFACE);
        songs.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        songs.setFixedCellHeight(56);
        songs.setCellRenderer(new SongRow(false, covers));
        resultPane.add(new JScrollPane(songs), "results");
        resultPane.add(empty, "empty");
        add(resultPane, BorderLayout.CENTER);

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

    Song getSelectedSong() {
        return songs.getSelectedValue();
    }

    private void filter(List<Song> catalog) {
        final String text = query.getText().trim().toLowerCase(Locale.ROOT);
        results.clear();
        for (Song song : catalog) {
            final String metadata = song.getTitle() + " " + song.getArtist() + " " + song.getAlbum();
            if (metadata.toLowerCase(Locale.ROOT).contains(text)) {
                results.addElement(song);
            }
        }
        final CardLayout layout = (CardLayout) resultPane.getLayout();
        layout.show(resultPane, results.isEmpty() ? "empty" : "results");
    }
}
