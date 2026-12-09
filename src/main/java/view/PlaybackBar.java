package view;

import static view.LibraryStyle.*;

import entity.Song;
import interface_adapter.shuffle.ShuffleController;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.plaf.basic.BasicSliderUI;
import use_case.shuffle.RepeatMode;

final class PlaybackBar extends JPanel {
  private final JLabel cover = new JLabel();
  private final JPanel songDetails = new JPanel(new CardLayout());
  private final JLabel emptyTitle = label("No song playing", 13, Font.PLAIN, MUTED);
  private final JLabel title = label("", 13, Font.PLAIN, TEXT);
  private final JLabel artist = label("", 12, Font.PLAIN, MUTED);
  private final JButton shuffle = transportButton(TransportIcon.SHUFFLE);
  private final JButton repeat = transportButton(TransportIcon.REPEAT);
  private final JButton previous = transportButton(TransportIcon.PREVIOUS);
  private final JButton toggle = transportButton(TransportIcon.PLAY);
  private final JButton next = transportButton(TransportIcon.NEXT);
  private final JSlider progress = new JSlider(0, 1, 0);
  private final JLabel elapsed = label("0:00", 11, Font.PLAIN, MUTED);
  private final JLabel duration = label("0:00", 11, Font.PLAIN, MUTED);
  private final Timer clock = new Timer(1000, event -> advance());
  private final CoverArtwork artwork;
  private final ShuffleController navigation;
  private List<Song> queue = Collections.emptyList();
  private int current = -1;
  private boolean shuffleEnabled;
  private Video video;
  private boolean updatingVideoPosition;
  private boolean videoReady;
  private boolean videoRequested;
  private boolean videoPlaying;

  interface Video {
    void seek(int seconds);
    void toggle();
    void stop();
  }

  PlaybackBar(CoverArtwork artwork, ShuffleController navigation) {
    this(artwork, navigation, enabled -> { });
  }

  PlaybackBar(CoverArtwork artwork, ShuffleController navigation,
      Consumer<Boolean> shuffleChanged) {
    super(new BorderLayout(24, 0));
    this.artwork = artwork;
    this.navigation = navigation;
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
    transport.add(shuffle);
    transport.add(previous);
    transport.add(toggle);
    transport.add(next);
    transport.add(repeat);
    player.add(transport, BorderLayout.NORTH);

    final JPanel timeline = new JPanel(new BorderLayout(10, 0));
    timeline.setOpaque(false);
    progress.setUI(new TimelineUI(progress));
    progress.setOpaque(false);
    progress.getAccessibleContext().setAccessibleName("Playback position");
    progress.addChangeListener(event -> {
      elapsed.setText(SongRow.formatTime(progress.getValue()));
      if (video != null && !updatingVideoPosition && !progress.getValueIsAdjusting()) {
        video.seek(progress.getValue());
      }
    });
    timeline.add(elapsed, BorderLayout.WEST);
    timeline.add(progress, BorderLayout.CENTER);
    timeline.add(duration, BorderLayout.EAST);
    player.add(timeline, BorderLayout.CENTER);
    add(player, BorderLayout.CENTER);

    shuffle.addActionListener(event -> {
      setShuffleEnabled(!shuffleEnabled);
      shuffleChanged.accept(shuffleEnabled);
    });
    repeat.addActionListener(event -> {
      navigation.cycleRepeat();
      updateControls();
    });
    previous.addActionListener(event -> select(navigation.previous()));
    next.addActionListener(event -> select(navigation.next()));
    toggle.addActionListener(event -> {
      if (video != null) {
        video.toggle();
        return;
      }
      if (!hasKnownDuration()) {
        return;
      }
      if (clock.isRunning()) {
        clock.stop();
      } else {
        if (progress.getValue() == progress.getMaximum()) {
          progress.setValue(0);
        }
        clock.start();
      }
      updateControls();
    });
    clear();
  }

  void play(List<Song> songs, int index, boolean shuffled) {
    if (index < 0 || index >= songs.size()) {
      return;
    }
    detachVideo();
    queue = new ArrayList<>(songs);
    shuffleEnabled = shuffled;
    navigation.start(queue.size(), index, shuffled);
    select(index);
  }

  void setShuffleEnabled(boolean enabled) {
    shuffleEnabled = enabled;
    navigation.setEnabled(enabled);
    updateControls();
  }

  void clear() {
    detachVideo();
    clock.stop();
    queue = Collections.emptyList();
    navigation.clear();
    shuffleEnabled = false;
    current = -1;
    videoRequested = false;
    firePropertyChange("currentSong", null, null);
    progress.setMaximum(1);
    progress.setValue(0);
    duration.setText("0:00");
    ((CardLayout) songDetails.getLayout()).show(songDetails, "empty");
    refreshArtwork();
    updateControls();
  }

  Song currentSong() {
    return current < 0 ? null : queue.get(current);
  }

  void prepareVideoPlayback() {
    videoRequested = true;
    clock.stop();
    progress.setValue(0);
    progress.setMaximum(1);
    duration.setText("—");
    updateControls();
  }

  void attachVideo(Video source) {
    detachVideo();
    prepareVideoPlayback();
    video = source;
    updateControls();
  }

  void updateVideoPosition(Video source, int position, int length, boolean playing) {
    if (video != source) {
      return;
    }
    videoReady = true;
    videoPlaying = playing;
    if (!progress.getValueIsAdjusting()) {
      updatingVideoPosition = true;
      try {
        progress.setMaximum(Math.max(1, length));
        progress.setValue(position);
        duration.setText(SongRow.formatDuration(length));
      } finally {
        updatingVideoPosition = false;
      }
    }
    updateControls();
  }

  void videoEnded(Video source) {
    if (video == source) {
      select(navigation.automaticNext());
    }
  }

  void detachVideo() {
    if (video == null) {
      return;
    }
    final Video detached = video;
    video = null;
    detached.stop();
    videoReady = false;
    videoPlaying = false;
    final int length = current < 0 ? 0 : queue.get(current).getDurationSeconds();
    progress.setValue(0);
    progress.setMaximum(Math.max(1, length));
    duration.setText(SongRow.formatDuration(length));
    updateControls();
  }

  void refreshArtwork() {
    cover.setIcon(artwork.icon(current < 0 ? null : queue.get(current).getArtwork(), 48));
  }

  private void select(int index) {
    if (index < 0 || index >= queue.size()) {
      return;
    }
    detachVideo();
    clock.stop();
    current = index;
    videoRequested = false;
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
    firePropertyChange("currentSong", null, song);
  }

  private void advance() {
    if (!clock.isRunning() || !hasKnownDuration() || progress.getValueIsAdjusting()) {
      return;
    }
    progress.setValue(progress.getValue() + 1);
    if (progress.getValue() >= progress.getMaximum()) {
      final int following = navigation.automaticNext();
      if (following >= 0) {
        select(following);
      } else {
        clock.stop();
        updateControls();
      }
    }
  }

  private boolean hasKnownDuration() {
    return current >= 0 && queue.get(current).getDurationSeconds() > 0;
  }

  private void updateControls() {
    shuffle.setEnabled(current >= 0 && (queue.size() > 1 || shuffleEnabled));
    shuffle.setSelected(shuffleEnabled);
    configure(shuffle, "Shuffle playback: " + (shuffleEnabled ? "On" : "Off"));
    final RepeatMode mode = navigation.getRepeatMode();
    repeat.setEnabled(current >= 0);
    repeat.setSelected(mode != RepeatMode.OFF);
    final TransportIcon repeatIcon = mode == RepeatMode.SONG
        ? TransportIcon.REPEAT_ONE : TransportIcon.REPEAT;
    repeat.setIcon(repeatIcon);
    repeat.setDisabledIcon(repeatIcon);
    configure(repeat, "Repeat: " + (mode == RepeatMode.PLAYLIST ? "Playlist"
        : mode == RepeatMode.SONG ? "Song" : "Off"));
    previous.setEnabled(navigation.hasPrevious());
    next.setEnabled(navigation.hasNext());
    if (video != null) {
      toggle.setEnabled(videoReady);
      progress.setEnabled(videoReady && progress.getMaximum() > 1);
      toggle.setIcon(videoPlaying ? TransportIcon.PAUSE : TransportIcon.PLAY);
      configure(toggle, videoPlaying ? "Pause" : "Play");
      return;
    }
    if (videoRequested) {
      toggle.setEnabled(false);
      progress.setEnabled(false);
      toggle.setIcon(TransportIcon.PLAY);
      configure(toggle, "Playback unavailable");
      return;
    }
    final boolean playable = hasKnownDuration();
    toggle.setEnabled(playable);
    progress.setEnabled(playable);
    toggle.setIcon(clock.isRunning() ? TransportIcon.PAUSE : TransportIcon.PLAY);
    if (current >= 0 && !playable) {
      configure(toggle, "Duration unavailable");
    } else {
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
    protected TrackListener createTrackListener(JSlider timeline) {
      return new TrackListener() {
        @Override
        public void mousePressed(MouseEvent event) {
          if (!timeline.isEnabled() || !SwingUtilities.isLeftMouseButton(event)) {
            return;
          }
          if (!thumbRect.contains(event.getPoint())) {
            timeline.setValue(valueForXPosition(event.getX()));
          }
          // Let Swing handle dragging when the pointer is on the thumb.
          if (thumbRect.contains(event.getPoint())) {
            super.mousePressed(event);
          } else if (timeline.isRequestFocusEnabled()) {
            timeline.requestFocusInWindow();
          }
        }
      };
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
      timeline.fillRoundRect(trackRect.x, y, trackRect.width, TRACK_HEIGHT, TRACK_HEIGHT,
          TRACK_HEIGHT);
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
    SHUFFLE, PREVIOUS, PLAY, PAUSE, NEXT, REPEAT, REPEAT_ONE;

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
      if (this == SHUFFLE || this == REPEAT || this == REPEAT_ONE) {
        icon.translate(3.4, 3.4);
        icon.scale(0.75, 0.75);
        paintModeIcon((AbstractButton) component, icon);
      } else if (this == PLAY || this == PAUSE) {
        icon.setColor(component.isEnabled() ? TEXT : SELECTED);
        icon.fillOval(0, 0, getIconWidth(), getIconHeight());
        icon.setColor(component.isEnabled() ? CANVAS : MUTED);
        if (this == PAUSE) {
          icon.fillRoundRect(12, 11, 4, 12, 2, 2);
          icon.fillRoundRect(18, 11, 4, 12, 2, 2);
        } else {
          icon.fillPolygon(new int[]{13, 13, 23}, new int[]{10, 24, 17}, 3);
        }
      } else {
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

    private void paintModeIcon(AbstractButton button, Graphics2D icon) {
      final boolean active = button.isEnabled() && button.isSelected();
      icon.setColor(active ? TEXT : MUTED);
      icon.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      if (this == SHUFFLE) {
        icon.drawPolyline(new int[]{7, 11, 23, 27}, new int[]{10, 10, 23, 23}, 4);
        icon.drawPolyline(new int[]{7, 11, 23, 27}, new int[]{23, 23, 10, 10}, 4);
        arrowRight(icon, 27, 10);
        arrowRight(icon, 27, 23);
      } else {
        icon.drawPolyline(new int[]{7, 7, 26}, new int[]{15, 9, 9}, 3);
        arrowRight(icon, 26, 9);
        icon.drawPolyline(new int[]{26, 26, 7}, new int[]{18, 24, 24}, 3);
        icon.drawPolyline(new int[]{11, 7, 11}, new int[]{20, 24, 28}, 3);
        if (this == REPEAT_ONE) {
          icon.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
          icon.drawString("1", 14, 21);
        }
      }
      if (active) {
        icon.fillOval(15, 30, 4, 4);
      }
    }

    private static void arrowRight(Graphics2D icon, int x, int y) {
      icon.drawPolyline(new int[]{x - 4, x, x - 4}, new int[]{y - 4, y, y + 4}, 3);
    }
  }

  private static void configure(JButton button, String description) {
    button.getAccessibleContext().setAccessibleName(description);
    button.setToolTipText(description);
  }
}
