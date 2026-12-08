package use_case.shuffle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ShuffleInteractorTest {
  private final ShuffleInteractor shuffle = new ShuffleInteractor(new Random(42));

  @Test
  void playsEveryOtherTrackExactlyOnceFromSelectedTrack() {
    shuffle.start(5, 2, true);
    final Set<Integer> played = new HashSet<>();
    played.add(2);
    assertFalse(shuffle.hasPrevious());
    while (shuffle.hasNext()) {
      assertTrue(played.add(shuffle.next()));
    }
    assertEquals(new HashSet<>(Arrays.asList(0, 1, 2, 3, 4)), played);
    assertEquals(-1, shuffle.next());
  }

  @Test
  void shuffledNavigationUsesRandomRatherThanSequentialOrder() {
    shuffle.start(5, 0, true);
    assertEquals(4, shuffle.next());
  }

  @Test
  void previousAndNextFollowSameShuffledOrder() {
    shuffle.start(4, 1, true);
    final int second = shuffle.next();
    final int third = shuffle.next();
    assertEquals(second, shuffle.previous());
    assertEquals(1, shuffle.previous());
    assertFalse(shuffle.hasPrevious());
    assertEquals(-1, shuffle.previous());
    assertEquals(second, shuffle.next());
    assertEquals(third, shuffle.next());
  }

  @Test
  void enablingShufflePreservesCurrentAndIncludesEarlierIndices() {
    shuffle.start(5, 4, false);
    assertFalse(shuffle.hasNext());
    shuffle.setEnabled(true);
    assertTrue(shuffle.hasNext());
    final Set<Integer> played = new HashSet<>();
    while (shuffle.hasNext()) {
      assertTrue(played.add(shuffle.next()));
    }
    assertEquals(new HashSet<>(Arrays.asList(0, 1, 2, 3)), played);
  }

  @Test
  void disablingShuffleRestoresSequentialNavigationFromCurrent() {
    shuffle.start(5, 0, true);
    final int current = shuffle.next();
    shuffle.setEnabled(false);
    assertEquals(current > 0, shuffle.hasPrevious());
    assertEquals(current < 4, shuffle.hasNext());
    if (current > 0) {
      assertEquals(current - 1, shuffle.previous());
      assertEquals(current, shuffle.next());
    }
    assertEquals(current < 4 ? current + 1 : -1, shuffle.next());
  }

  @Test
  void repeatedEnableDoesNotRestartQueueAndNewPlaybackDoes() {
    shuffle.start(2, 0, true);
    assertEquals(1, shuffle.next());
    shuffle.setEnabled(true);
    assertFalse(shuffle.hasNext());
    shuffle.start(2, 1, true);
    assertEquals(0, shuffle.next());
    assertFalse(shuffle.hasNext());
  }

  @Test
  void handlesSingleSongClearAndInvalidQueue() {
    shuffle.start(1, 0, true);
    assertFalse(shuffle.hasNext());
    assertFalse(shuffle.hasPrevious());
    shuffle.clear();
    shuffle.setEnabled(true);
    assertEquals(-1, shuffle.next());
    assertEquals(-1, shuffle.previous());
    assertThrows(IllegalArgumentException.class, () -> shuffle.start(0, 0, true));
    assertThrows(IllegalArgumentException.class, () -> shuffle.start(2, 2, true));
  }
  @Test
  void repeatPlaylistWrapsWithoutChangingTraversalOrder() {
    shuffle.start(4, 2, true);
    shuffle.cycleRepeat();
    assertEquals(RepeatMode.PLAYLIST, shuffle.getRepeatMode());
    final int second = shuffle.next();
    final int third = shuffle.next();
    final int fourth = shuffle.next();
    assertEquals(4, new HashSet<>(Arrays.asList(2, second, third, fourth)).size());
    assertEquals(2, shuffle.automaticNext());
    assertEquals(second, shuffle.next());
    shuffle.start(3, 2, false);
    assertEquals(0, shuffle.automaticNext());
  }

  @Test
  void repeatSongOnlyAffectsAutomaticAdvancementAndCyclesOff() {
    shuffle.start(3, 1, false);
    shuffle.cycleRepeat();
    shuffle.cycleRepeat();
    assertEquals(RepeatMode.SONG, shuffle.getRepeatMode());
    assertEquals(1, shuffle.automaticNext());
    assertEquals(2, shuffle.next());
    assertEquals(2, shuffle.automaticNext());
    assertFalse(shuffle.hasNext());
    shuffle.cycleRepeat();
    assertEquals(RepeatMode.OFF, shuffle.getRepeatMode());
    assertEquals(-1, shuffle.automaticNext());
  }

  @Test
  void repeatHandlesSingleSongAndClearsOnSessionReset() {
    shuffle.start(1, 0, false);
    shuffle.cycleRepeat();
    assertEquals(0, shuffle.automaticNext());
    shuffle.cycleRepeat();
    assertEquals(0, shuffle.automaticNext());
    shuffle.clear();
    assertEquals(RepeatMode.OFF, shuffle.getRepeatMode());
    assertEquals(-1, shuffle.automaticNext());
    assertFalse(shuffle.hasNext());
  }
}
