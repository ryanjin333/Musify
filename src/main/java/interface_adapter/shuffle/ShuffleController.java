package interface_adapter.shuffle;

import use_case.shuffle.ShuffleInputBoundary;

/** Forwards playback navigation requests to the shuffle use case. */
public final class ShuffleController {
  private final ShuffleInputBoundary interactor;

  public ShuffleController(ShuffleInputBoundary interactor) {
    this.interactor = interactor;
  }

  public void start(int size, int current, boolean enabled) {
    interactor.start(size, current, enabled);
  }

  public void setEnabled(boolean enabled) {
    interactor.setEnabled(enabled);
  }

  public boolean hasNext() {
    return interactor.hasNext();
  }

  public boolean hasPrevious() {
    return interactor.hasPrevious();
  }

  public int next() {
    return interactor.next();
  }

  public int previous() {
    return interactor.previous();
  }

  public void clear() {
    interactor.clear();
  }
}
