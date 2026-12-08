package use_case.shuffle;

/** Controls the navigation order of a temporary playback queue. */
public interface ShuffleInputBoundary {
  void start(int size, int current, boolean enabled);

  void setEnabled(boolean enabled);

  boolean hasNext();

  boolean hasPrevious();

  int next();

  int previous();

  void clear();
}
