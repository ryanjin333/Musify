package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Song;
import interface_adapter.shuffle.ShuffleController;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import use_case.shuffle.ShuffleInteractor;

/** Verifies simulated playback controls for recordings with incomplete metadata. */
class PlaybackBarTest {
  private static final Song UNKNOWN = new Song("musicbrainz:unknown", "Unknown length",
      "Artist", "Album", 0, null);
  private static final Song KNOWN = new Song("musicbrainz:known", "Known length",
      "Artist", "Album", 184, null);

  @Test
  void distinguishesUnknownDurationFromZeroElapsedTime() {
    assertEquals("—", SongRow.formatDuration(0));
    assertEquals("—", SongRow.formatDuration(-1));
    assertEquals("3:04", SongRow.formatDuration(184));
    assertEquals("0:00", SongRow.formatTime(0));
  }

  @Test
  void unknownDurationDisablesTimedControlsButAllowsNextTrack() throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      final PlaybackBar player = new PlaybackBar(new CoverArtwork(() -> { }),
          new ShuffleController(new ShuffleInteractor()));
      try {
        player.play(Arrays.asList(UNKNOWN, KNOWN), 0, false);
        assertFalse(button(player, "Duration unavailable").isEnabled());
        assertFalse(slider(player).isEnabled());
        assertTrue(hasLabel(player, "—"));
        final JButton next = button(player, "Next song");
        assertTrue(next.isEnabled());
        next.doClick(0);
        assertTrue(button(player, "Pause demo").isEnabled());
        assertTrue(slider(player).isEnabled());
        assertEquals(184, slider(player).getMaximum());
        assertTrue(hasLabel(player, "3:04"));
      } finally {
        player.clear();
      }
    });
  }

  @Test
  void clickingTimelineSeeksToClickedPosition() throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      final PlaybackBar player = new PlaybackBar(new CoverArtwork(() -> { }),
          new ShuffleController(new ShuffleInteractor()));
      try {
        player.play(Collections.singletonList(KNOWN), 0, false);
        button(player, "Pause demo").doClick(0);
        final JSlider timeline = slider(player);
        timeline.setSize(400, 24);
        final BufferedImage image = new BufferedImage(400, 24, BufferedImage.TYPE_INT_ARGB);
        final Graphics graphics = image.getGraphics();
        try {
          timeline.paint(graphics);
        } finally {
          graphics.dispose();
        }

        clickTimeline(timeline, 300);
        assertEquals(139, timeline.getValue(), 3);
        clickTimeline(timeline, 100);
        assertEquals(45, timeline.getValue(), 3);
        assertTrue(hasLabel(player, SongRow.formatTime(timeline.getValue())));
      } finally {
        player.clear();
      }
    });
  }

  @Test
  void videoPositionUpdatesTheBarWithoutSendingASeekBack() throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      final PlaybackBar player = new PlaybackBar(new CoverArtwork(() -> { }),
          new ShuffleController(new ShuffleInteractor()));
      final java.util.List<Integer> seeks = new java.util.ArrayList<>();
      final PlaybackBar.Video video = new PlaybackBar.Video() {
        public void seek(int seconds) {
          seeks.add(seconds);
        }

        public void toggle() {
        }

        public void stop() {
        }
      };
      try {
        player.play(Arrays.asList(UNKNOWN, KNOWN), 1, false);
        player.attachVideo(video);
        player.updateVideoPosition(video, 24, 120, false);
        assertEquals(24, slider(player).getValue());
        assertEquals(120, slider(player).getMaximum());
        assertTrue(seeks.isEmpty());

        slider(player).setValue(70);
        assertEquals(Collections.singletonList(70), seeks);

        player.play(Collections.singletonList(UNKNOWN), 0, false);
        assertEquals(UNKNOWN, player.currentSong());
      } finally {
        player.clear();
      }
    });
  }

  private static void clickTimeline(JSlider timeline, int x) {
    timeline.dispatchEvent(new MouseEvent(timeline, MouseEvent.MOUSE_PRESSED,
        0, InputEvent.BUTTON1_DOWN_MASK, x, 12, 1, false, MouseEvent.BUTTON1));
    timeline.dispatchEvent(new MouseEvent(timeline, MouseEvent.MOUSE_RELEASED,
        0, 0, x, 12, 1, false, MouseEvent.BUTTON1));
  }

  @Test
  void selectingUnknownTrackStopsPreviouslyRunningDemo() throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      final PlaybackBar player = new PlaybackBar(new CoverArtwork(() -> { }),
          new ShuffleController(new ShuffleInteractor()));
      try {
        player.play(Arrays.asList(KNOWN, UNKNOWN), 0, false);
        assertTrue(button(player, "Pause demo").isEnabled());
        button(player, "Next song").doClick(0);
        assertFalse(button(player, "Duration unavailable").isEnabled());
        assertFalse(slider(player).isEnabled());
        assertTrue(button(player, "Previous song").isEnabled());
        button(player, "Previous song").doClick(0);
        assertTrue(button(player, "Pause demo").isEnabled());
        player.play(Collections.singletonList(UNKNOWN), 0, false);
        assertFalse(button(player, "Next song").isEnabled());
        assertFalse(button(player, "Previous song").isEnabled());
      } finally {
        player.clear();
      }
    });
  }

  @Test
  void togglingShuffleKeepsCurrentProgressAndNextUsesRandomOrder() throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      final Song third = new Song("three", "Third", "Artist", "Album", 60, null);
      final PlaybackBar player = new PlaybackBar(new CoverArtwork(() -> { }),
          new ShuffleController(new ShuffleInteractor(new Random(42))));
      try {
        player.play(Arrays.asList(KNOWN, third, UNKNOWN), 2, false);
        assertFalse(button(player, "Next song").isEnabled());
        player.setShuffleEnabled(true);
        assertTrue(hasLabel(player, "Unknown length"));
        assertTrue(button(player, "Next song").isEnabled());
        button(player, "Next song").doClick(0);
        assertTrue(hasLabel(player, "Known length"));
        assertTrue(button(player, "Pause demo").isEnabled());
        slider(player).setValue(20);
        player.setShuffleEnabled(false);
        assertEquals(20, slider(player).getValue());
        assertTrue(hasLabel(player, "Known length"));
        button(player, "Next song").doClick(0);
        assertTrue(hasLabel(player, "Third"));
      } finally {
        player.clear();
      }
    });
  }

  @Test
  void naturalEndUsesShuffledNextEvenFromLastPlaylistIndex() throws Exception {
    final CountDownLatch advanced = new CountDownLatch(1);
    final PlaybackBar[] holder = new PlaybackBar[1];
    try {
      SwingUtilities.invokeAndWait(() -> {
        final Song ending = new Song("short", "Ending", "Artist", "Album", 1, null);
        final PlaybackBar player = new PlaybackBar(new CoverArtwork(() -> { }),
            new ShuffleController(new ShuffleInteractor(new Random(42))));
        holder[0] = player;
        player.play(Arrays.asList(KNOWN, ending), 1, true);
        slider(player).addChangeListener(event -> {
          if (slider(player).getMaximum() == KNOWN.getDurationSeconds()) {
            advanced.countDown();
          }
        });
      });
      assertTrue(advanced.await(5, TimeUnit.SECONDS), "Playback never advanced");
      SwingUtilities.invokeAndWait(() -> assertTrue(hasLabel(holder[0], "Known length")));
    } finally {
      if (holder[0] != null) {
        SwingUtilities.invokeAndWait(holder[0]::clear);
      }
    }
  }

  @Test
  void playbackButtonsCycleRepeatAndPreserveProgressWhenToggled() throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      final PlaybackBar player = new PlaybackBar(new CoverArtwork(() -> { }),
          new ShuffleController(new ShuffleInteractor()));
      try {
        player.play(Arrays.asList(KNOWN, UNKNOWN), 0, false);
        slider(player).setValue(20);
        final JButton shuffle = button(player, "Shuffle playback: Off");
        shuffle.doClick(0);
        assertTrue(button(player, "Shuffle playback: On").isSelected());
        assertEquals(20, slider(player).getValue());
        shuffle.doClick(0);
        assertFalse(button(player, "Shuffle playback: Off").isSelected());
        final JButton repeat = button(player, "Repeat: Off");
        repeat.doClick(0);
        assertTrue(button(player, "Repeat: Playlist").isSelected());
        repeat.doClick(0);
        assertTrue(button(player, "Repeat: Song").isSelected());
        assertEquals(20, slider(player).getValue());
        button(player, "Next song").doClick(0);
        assertTrue(hasLabel(player, "Unknown length"));
        repeat.doClick(0);
        assertFalse(button(player, "Repeat: Off").isSelected());
      } finally {
        player.clear();
      }
    });
  }

  @Test
  void naturalEndRepeatsCurrentSongInsteadOfAdvancing() throws Exception {
    final CountDownLatch repeated = new CountDownLatch(1);
    final PlaybackBar[] holder = new PlaybackBar[1];
    try {
      SwingUtilities.invokeAndWait(() -> {
        final Song shortSong = new Song("short", "Short", "Artist", "Album", 1, null);
        final PlaybackBar player = new PlaybackBar(new CoverArtwork(() -> { }),
            new ShuffleController(new ShuffleInteractor()));
        holder[0] = player;
        player.play(Arrays.asList(shortSong, KNOWN), 0, false);
        final JButton repeat = button(player, "Repeat: Off");
        repeat.doClick(0);
        repeat.doClick(0);
        slider(player).addChangeListener(event -> {
          if (slider(player).getValue() == 0) {
            repeated.countDown();
          }
        });
      });
      assertTrue(repeated.await(5, TimeUnit.SECONDS));
      SwingUtilities.invokeAndWait(() -> {
        assertTrue(hasLabel(holder[0], "Short"));
        assertTrue(button(holder[0], "Pause demo").isEnabled());
      });
    } finally {
      if (holder[0] != null) {
        SwingUtilities.invokeAndWait(holder[0]::clear);
      }
    }
  }

  private JButton button(Container parent, String name) {
    final JButton result = findButton(parent, name);
    if (result == null) {
      throw new AssertionError("Missing playback button: " + name);
    }
    return result;
  }

  private JButton findButton(Container parent, String name) {
    for (Component child : parent.getComponents()) {
      if (child instanceof JButton
          && name.equals(child.getAccessibleContext().getAccessibleName())) {
        return (JButton) child;
      }
      if (child instanceof Container) {
        final JButton result = findButton((Container) child, name);
        if (result != null) {
          return result;
        }
      }
    }
    return null;
  }

  private JSlider slider(Container parent) {
    final JSlider result = findSlider(parent);
    if (result == null) {
      throw new AssertionError("Missing playback timeline");
    }
    return result;
  }

  private JSlider findSlider(Container parent) {
    for (Component child : parent.getComponents()) {
      if (child instanceof JSlider) {
        return (JSlider) child;
      }
      if (child instanceof Container) {
        final JSlider result = findSlider((Container) child);
        if (result != null) {
          return result;
        }
      }
    }
    return null;
  }

  private boolean hasLabel(Container parent, String text) {
    for (Component child : parent.getComponents()) {
      if (child instanceof JLabel && text.equals(((JLabel) child).getText())) {
        return true;
      }
      if (child instanceof Container && hasLabel((Container) child, text)) {
        return true;
      }
    }
    return false;
  }
}
