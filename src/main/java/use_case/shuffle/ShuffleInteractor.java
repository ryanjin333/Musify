package use_case.shuffle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/** Chooses playback indices without modifying a playlist or its storage. */
public final class ShuffleInteractor implements ShuffleInputBoundary {
  private final Random random;
  private final List<Integer> order = new ArrayList<>();
  private int size;
  private int current = -1;
  private int position;
  private boolean enabled;
  private RepeatMode repeatMode = RepeatMode.OFF;

  public ShuffleInteractor() {
    this(new Random());
  }

  public ShuffleInteractor(Random random) {
    this.random = Objects.requireNonNull(random);
  }

  @Override
  public void start(int size, int current, boolean enabled) {
    if (size < 1 || current < 0 || current >= size) {
      throw new IllegalArgumentException("Invalid playback queue or starting index.");
    }
    this.size = size;
    this.current = current;
    this.enabled = enabled;
    rebuildOrder();
  }

  @Override
  public void setEnabled(boolean enabled) {
    if (this.enabled != enabled) {
      this.enabled = enabled;
      rebuildOrder();
    }
  }

  private void rebuildOrder() {
    order.clear();
    position = 0;
    if (current < 0) {
      return;
    }
    if (enabled) {
      for (int i = 0; i < size; i++) {
        if (i != current) {
          order.add(i);
        }
      }
      Collections.shuffle(order, random);
      order.add(0, current);
    } else {
      for (int i = 0; i < size; i++) {
        order.add(i);
      }
      position = current;
    }
  }

  @Override
  public RepeatMode getRepeatMode() {
    return repeatMode;
  }

  @Override
  public void cycleRepeat() {
    repeatMode = repeatMode.cycle();
  }

  @Override
  public int automaticNext() {
    return repeatMode == RepeatMode.SONG ? current : next();
  }

  @Override
  public boolean hasNext() {
    return current >= 0 && (position + 1 < order.size()
        || repeatMode == RepeatMode.PLAYLIST);
  }

  @Override
  public boolean hasPrevious() {
    return current >= 0 && position > 0;
  }

  @Override
  public int next() {
    if (!hasNext()) {
      return -1;
    }
    position = (position + 1) % order.size();
    current = order.get(position);
    return current;
  }

  @Override
  public int previous() {
    if (!hasPrevious()) {
      return -1;
    }
    current = order.get(--position);
    return current;
  }

  @Override
  public void clear() {
    size = 0;
    current = -1;
    position = 0;
    enabled = false;
    repeatMode = RepeatMode.OFF;
    order.clear();
  }
}
