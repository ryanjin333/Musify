package view;

import entity.Song;

import javax.swing.*;
import javax.swing.plaf.basic.BasicSliderUI;
import java.awt.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static view.LibraryStyle.*;

final class PlaybackBar extends JPanel {
    private final JLabel cover = new JLabel();
    private final JPanel songDetails = new JPanel(new CardLayout());
    private final JLabel emptyTitle = label("No song playing", 13, Font.PLAIN, MUTED);
    private final JLabel title = label("", 13, Font.PLAIN, TEXT);
    private final JLabel artist = label("", 12, Font.PLAIN, MUTED);
    private final JButton previous = transportButton(TransportIcon.PREVIOUS);
    private final JButton toggle = transportButton(TransportIcon.PLAY);
    private final JButton next = transportButton(TransportIcon.NEXT);
    private final JSlider progress = new JSlider(0, 1, 0);
    private final JLabel elapsed = label("0:00", 11, Font.PLAIN, MUTED);
    private final JLabel duration = label("0:00", 11, Font.PLAIN, MUTED);
    private final Timer clock = new Timer(1000, event -> advance());
    private final CoverArtwork artwork;
    private List<Song> queue = Collections.emptyList();
    private int current = -1;

    PlaybackBar(CoverArtwork artwork) {
        super(new BorderLayout(24, 0));
        this.artwork = artwork;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(3, 16, 8, 16));

        final JPanel info = new JPanel(new BorderLayout(10, 0));
        info.setOpaque(false);
        info.setPreferredSize(new Dimension(225, 52));
        info.add(cover, BorderLayout.WEST);
        final JPanel metadata = new JPanel();
        metadata.setLayout(new BoxLayout(metadata, BoxLayout.Y_AXIS));
        metadata.setOpaque(false);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        artist.setAlignmentX(Component.LEFT_ALIGNMENT);
        metadata.add(Box.createVerticalGlue());
        metadata.add(title);
        metadata.add(Box.createVerticalStrut(2));
        metadata.add(artist);
        metadata.add(Box.createVerticalGlue());
        songDetails.setOpaque(false);
        songDetails.add(metadata, "song");
        songDetails.add(emptyTitle, "empty");
        info.add(songDetails, BorderLayout.CENTER);
        add(info, BorderLayout.WEST);

        final JPanel player = new JPanel(new BorderLayout(0, 3));
        player.setOpaque(false);
        final JPanel transport = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        transport.setOpaque(false);
        configure(previous, "Previous song");
        configure(toggle, "Play demo");
        configure(next, "Next song");
        transport.add(previous);
        transport.add(toggle);
        transport.add(next);
        player.add(transport, BorderLayout.NORTH);

        final JPanel timeline = new JPanel(new BorderLayout(10, 0));
        timeline.setOpaque(false);
        progress.setUI(new TimelineUI(progress));
        progress.setOpaque(false);
        progress.getAccessibleContext().setAccessibleName("Playback position");
        progress.addChangeListener(event -> elapsed.setText(SongRow.formatTime(progress.getValue())));
        timeline.add(elapsed, BorderLayout.WEST);
        timeline.add(progress, BorderLayout.CENTER);
        timeline.add(duration, BorderLayout.EAST);
        player.add(timeline, BorderLayout.CENTER);
        add(player, BorderLayout.CENTER);

        previous.addActionListener(event -> select(current - 1));
        next.addActionListener(event -> select(current + 1));
        toggle.addActionListener(event -> {
            if (!hasKnownDuration()) {
                return;
            }
            if (clock.isRunning()) {
                clock.stop();
            }
            else {
                if (progress.getValue() == progress.getMaximum()) {
                    progress.setValue(0);
                }
                clock.start();
            }
            updateControls();
        });
        clear();
    }

    void play(List<Song> songs, int index) {
        queue = new ArrayList<>(songs);
        select(index);
    }

    void clear() {
        clock.stop();
        queue = Collections.emptyList();
        current = -1;
        progress.setMaximum(1);
        progress.setValue(0);
        duration.setText("0:00");
        ((CardLayout) songDetails.getLayout()).show(songDetails, "empty");
        refreshArtwork();
        updateControls();
    }

    void refreshArtwork() {
        cover.setIcon(artwork.icon(current < 0 ? null : queue.get(current).getArtwork(), 48));
    }

    private void select(int index) {
        if (index < 0 || index >= queue.size()) {
            return;
        }
        clock.stop();
        current = index;
        final Song song = queue.get(current);
        title.setText(song.getTitle());
        artist.setText(song.getArtist());
        ((CardLayout) songDetails.getLayout()).show(songDetails, "song");
        refreshArtwork();
        progress.setMaximum(Math.max(1, song.getDurationSeconds()));
        progress.setValue(0);
        duration.setText(SongRow.formatDuration(song.getDurationSeconds()));
        if (hasKnownDuration()) {
            clock.start();
        }
        updateControls();
    }

    private void advance() {
        if (!clock.isRunning() || !hasKnownDuration() || progress.getValueIsAdjusting()) {
            return;
        }
        progress.setValue(progress.getValue() + 1);
        if (progress.getValue() >= progress.getMaximum()) {
            if (current + 1 < queue.size()) {
                select(current + 1);
            }
            else {
                clock.stop();
                updateControls();
            }
        }
    }

    private boolean hasKnownDuration() {
        return current >= 0 && queue.get(current).getDurationSeconds() > 0;
    }

    private void updateControls() {
        previous.setEnabled(current > 0);
        next.setEnabled(current >= 0 && current + 1 < queue.size());
        final boolean playable = hasKnownDuration();
        toggle.setEnabled(playable);
        progress.setEnabled(playable);
        toggle.setIcon(clock.isRunning() ? TransportIcon.PAUSE : TransportIcon.PLAY);
        if (current >= 0 && !playable) {
            configure(toggle, "Duration unavailable");
        }
        else {
            configure(toggle, clock.isRunning() ? "Pause demo" : "Play demo");
        }
    }

    private static JButton transportButton(TransportIcon icon) {
        final JButton button = button("", SELECTED, TEXT);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setPreferredSize(new Dimension(38, 38));
        button.setBorder(BorderFactory.createEmptyBorder());
        button.setIcon(icon);
        button.setDisabledIcon(icon);
        return button;
    }

    private static final class TimelineUI extends BasicSliderUI {
        private static final int TRACK_HEIGHT = 4;

        TimelineUI(JSlider slider) {
            super(slider);
        }

        @Override
        protected Dimension getThumbSize() {
            return new Dimension(12, 12);
        }

        @Override
        public void paintFocus(Graphics graphics) {
        }

        @Override
        public void paintTrack(Graphics graphics) {
            final Graphics2D timeline = (Graphics2D) graphics.create();
            timeline.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            final int y = trackRect.y + (trackRect.height - TRACK_HEIGHT) / 2;
            timeline.setColor(SELECTED);
            timeline.fillRoundRect(trackRect.x, y, trackRect.width, TRACK_HEIGHT, TRACK_HEIGHT, TRACK_HEIGHT);
            final int first = xPositionForValue(slider.getMinimum());
            final int current = xPositionForValue(slider.getValue());
            if (slider.isEnabled() && first != current) {
                timeline.setColor(TEXT);
                timeline.fillRoundRect(Math.min(first, current), y, Math.abs(current - first),
                        TRACK_HEIGHT, TRACK_HEIGHT, TRACK_HEIGHT);
            }
            timeline.dispose();
        }

        @Override
        public void paintThumb(Graphics graphics) {
            final Graphics2D thumb = (Graphics2D) graphics.create();
            thumb.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            thumb.setColor(slider.isEnabled() ? TEXT : SELECTED);
            thumb.fillOval(thumbRect.x, thumbRect.y, thumbRect.width, thumbRect.height);
            thumb.dispose();
        }
    }

    private enum TransportIcon implements Icon {
        PREVIOUS, PLAY, PAUSE, NEXT;

        @Override
        public int getIconWidth() {
            return 34;
        }

        @Override
        public int getIconHeight() {
            return 34;
        }

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            final Graphics2D icon = (Graphics2D) graphics.create();
            icon.translate(x, y);
            icon.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (this == PLAY || this == PAUSE) {
                icon.setColor(component.isEnabled() ? TEXT : SELECTED);
                icon.fillOval(0, 0, getIconWidth(), getIconHeight());
                icon.setColor(component.isEnabled() ? CANVAS : MUTED);
                if (this == PAUSE) {
                    icon.fillRoundRect(12, 11, 4, 12, 2, 2);
                    icon.fillRoundRect(18, 11, 4, 12, 2, 2);
                }
                else {
                    icon.fillPolygon(new int[]{13, 13, 23}, new int[]{10, 24, 17}, 3);
                }
            }
            else {
                icon.setColor(component.isEnabled() ? TEXT : MUTED);
                if (this == PREVIOUS) {
                    icon.translate(34, 0);
                    icon.scale(-1, 1);
                }
                icon.fillPolygon(new int[]{9, 9, 21}, new int[]{10, 24, 17}, 3);
                icon.fillRoundRect(22, 10, 3, 14, 2, 2);
            }
            icon.dispose();
        }
    }

    private static void configure(JButton button, String description) {
        button.getAccessibleContext().setAccessibleName(description);
        button.setToolTipText(description);
    }
}
