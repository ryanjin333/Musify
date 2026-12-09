package use_case.spotify;

import entity.Song;
import java.io.IOException;

public interface SpotifyPlayback {
  String play(Song song) throws IOException;

  void setPlaying(boolean playing) throws IOException;

  void seek(int seconds) throws IOException;

  State state();

  void close();

  final class State {
    public final String track;
    public final int seconds;
    public final int duration;
    public final boolean playing;
    public final long finished;
    public final String error;

    public State(String track, int seconds, int duration, boolean playing, long finished,
        String error) {
      this.track = track;
      this.seconds = seconds;
      this.duration = duration;
      this.playing = playing;
      this.finished = finished;
      this.error = error;
    }
  }
}
