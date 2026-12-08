package use_case.shuffle;

/** Determines what happens when a song or playback queue finishes. */
public enum RepeatMode {
  OFF, PLAYLIST, SONG;

  public RepeatMode cycle() {
    switch (this) {
      case OFF:
        return PLAYLIST;
      case PLAYLIST:
        return SONG;
      default:
        return OFF;
    }
  }
}
