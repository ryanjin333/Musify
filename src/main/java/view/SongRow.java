package view;

import entity.Song;

import javax.swing.*;
import java.awt.*;
import java.util.Locale;

import static view.LibraryStyle.*;

final class SongRow extends JPanel implements ListCellRenderer<Song> {
    static final int HEIGHT = 56;
    static final int MENU_WIDTH = 36;
    private static final int COVER_SIZE = 38;
    private static final int INSET = 12;
    private final JLabel index = label("", 12, Font.PLAIN, MUTED);
    private final JLabel cover = new JLabel();
    private final JLabel title = label("", 14, Font.PLAIN, TEXT);
    private final JLabel artist = label("", 12, Font.PLAIN, MUTED);
    private final JLabel album = label("", 12, Font.PLAIN, MUTED);
    private final JLabel duration = label("", 12, Font.PLAIN, MUTED);
    private final CoverArtwork artwork;
    private Color highlight;

    SongRow(CoverArtwork artwork) {
        super(new BorderLayout(INSET, 0));
        this.artwork = artwork;
        setOpaque(false);
        addColumns(this, index, recording(), album, duration, menuLabel("⋯"));
    }

    static JComponent header() {
        final JPanel header = new JPanel(new BorderLayout(INSET, 0));
        header.setOpaque(false);
        final JLabel time = label("Time", 12, Font.BOLD, MUTED);
        time.setHorizontalAlignment(SwingConstants.TRAILING);
        addColumns(header, label("#", 12, Font.BOLD, MUTED),
                label("Title", 12, Font.BOLD, MUTED), label("Album", 12, Font.BOLD, MUTED),
                time, menuLabel(""));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, LINE),
                BorderFactory.createEmptyBorder(0, INSET, 8, INSET)));
        return header;
    }

    private static void addColumns(JPanel row, JLabel index, JComponent title, JLabel album,
                                   JLabel time, JLabel menu) {
        row.setBorder(BorderFactory.createEmptyBorder(7, INSET, 7, INSET));
        index.setPreferredSize(new Dimension(20, 20));
        index.setHorizontalAlignment(SwingConstants.CENTER);
        time.setPreferredSize(new Dimension(34, 20));
        final JPanel titles = new JPanel(new GridLayout(1, 2, 12, 0));
        titles.setOpaque(false);
        titles.add(title);
        titles.add(album);
        final JPanel tail = new JPanel(new BorderLayout());
        tail.setOpaque(false);
        tail.add(time, BorderLayout.CENTER);
        tail.add(menu, BorderLayout.EAST);
        row.add(index, BorderLayout.WEST);
        row.add(titles, BorderLayout.CENTER);
        row.add(tail, BorderLayout.EAST);
    }

    private static JLabel menuLabel(String text) {
        final JLabel menu = label(text, 16, Font.PLAIN, MUTED);
        menu.setPreferredSize(new Dimension(MENU_WIDTH, 20));
        menu.setHorizontalAlignment(SwingConstants.TRAILING);
        return menu;
    }

    private JPanel recording() {
        final JPanel recording = new JPanel(new BorderLayout(10, 0));
        recording.setOpaque(false);
        cover.setPreferredSize(new Dimension(COVER_SIZE, COVER_SIZE));
        cover.setHorizontalAlignment(SwingConstants.CENTER);
        recording.add(cover, BorderLayout.WEST);
        final JPanel name = new JPanel(new GridLayout(2, 1, 0, 1));
        name.setOpaque(false);
        name.add(title);
        name.add(artist);
        recording.add(name, BorderLayout.CENTER);
        return recording;
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends Song> list, Song song, int row,
                                                   boolean selected, boolean focused) {
        highlight = selected ? SELECTED : null;
        index.setText(Integer.toString(row + 1));
        title.setText(song.getTitle());
        artist.setText(song.getArtist());
        album.setText(song.getAlbum());
        duration.setHorizontalAlignment(SwingConstants.TRAILING);
        duration.setText(formatDuration(song.getDurationSeconds()));
        cover.setIcon(artwork.icon(song.getArtwork(), COVER_SIZE));
        return this;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (highlight != null) {
            final Graphics2D rounded = (Graphics2D) graphics.create();
            rounded.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            rounded.setColor(highlight);
            rounded.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 14, 14);
            rounded.dispose();
        }
        super.paintComponent(graphics);
    }

    static String formatDuration(int seconds) {
        return seconds > 0 ? formatTime(seconds) : "—";
    }

    static String formatTime(int seconds) {
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }
}
