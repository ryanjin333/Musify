package view;

import entity.Song;

import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLConnection;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import static view.LibraryStyle.*;

final class SongRow extends JPanel implements ListCellRenderer<Song> {
    private static final int COVER_SIZE = 38;
    private final JLabel index = label("", 12, Font.PLAIN, MUTED);
    private final JLabel cover = new JLabel();
    private final JLabel title = label("", 14, Font.PLAIN, TEXT);
    private final JLabel artist = label("", 12, Font.PLAIN, MUTED);
    private final JLabel album = label("", 12, Font.PLAIN, MUTED);
    private final JLabel duration = label("", 12, Font.PLAIN, MUTED);
    private final boolean numbered;
    private final Map<URI, ImageIcon> covers;

    SongRow(boolean numbered, Map<URI, ImageIcon> covers) {
        super(new BorderLayout(12, 0));
        this.numbered = numbered;
        this.covers = covers;
        setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));

        final JPanel recording = new JPanel(new BorderLayout(10, 0));
        recording.setOpaque(false);
        cover.setPreferredSize(new Dimension(COVER_SIZE, COVER_SIZE));
        cover.setOpaque(true);
        cover.setBackground(SELECTED);
        cover.setHorizontalAlignment(SwingConstants.CENTER);
        recording.add(cover, BorderLayout.WEST);

        final JPanel name = new JPanel(new GridLayout(2, 1, 0, 1));
        name.setOpaque(false);
        name.add(title);
        name.add(artist);
        recording.add(name, BorderLayout.CENTER);
        add(recording, BorderLayout.CENTER);

        final JPanel details = new JPanel(new BorderLayout(12, 0));
        details.setOpaque(false);
        album.setPreferredSize(new Dimension(145, COVER_SIZE));
        duration.setPreferredSize(new Dimension(40, COVER_SIZE));
        duration.setHorizontalAlignment(SwingConstants.TRAILING);
        details.add(album, BorderLayout.CENTER);
        details.add(duration, BorderLayout.EAST);
        add(details, BorderLayout.EAST);

        if (numbered) {
            index.setPreferredSize(new Dimension(22, COVER_SIZE));
            index.setHorizontalAlignment(SwingConstants.TRAILING);
            add(index, BorderLayout.WEST);
        }
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends Song> list, Song song, int row,
                                                   boolean selected, boolean focused) {
        setBackground(selected ? SELECTED : list.getBackground());
        index.setText(numbered ? Integer.toString(row + 1) : "");
        title.setText(song.getTitle());
        artist.setText(song.getArtist());
        album.setText(song.getAlbum());
        final int seconds = song.getDurationSeconds();
        duration.setText(String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60));
        cover.setIcon(coverFor(song.getArtwork(), list));
        return this;
    }

    private ImageIcon coverFor(URI artwork, JList<?> list) {
        if (artwork != null && "https".equalsIgnoreCase(artwork.getScheme()) && !covers.containsKey(artwork)) {
            covers.put(artwork, null);
            new SwingWorker<ImageIcon, Void>() {
                @Override
                protected ImageIcon doInBackground() throws IOException {
                    final URLConnection connection = artwork.toURL().openConnection();
                    connection.setConnectTimeout(4000);
                    connection.setReadTimeout(4000);
                    try (InputStream stream = connection.getInputStream()) {
                        final Image image = ImageIO.read(stream);
                        return image == null ? null
                                : new ImageIcon(image.getScaledInstance(COVER_SIZE, COVER_SIZE, Image.SCALE_SMOOTH));
                    }
                }

                @Override
                protected void done() {
                    try {
                        covers.put(artwork, get());
                    }
                    catch (ExecutionException exception) {
                        covers.put(artwork, null);
                    }
                    catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                    }
                    list.repaint();
                }
            }.execute();
        }
        return covers.get(artwork);
    }
}
