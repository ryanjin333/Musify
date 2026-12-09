package view;

import entity.Song;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import use_case.spotify.SpotifyPlayback;

final class SpotifyPlaybackController {
  private final PlaybackBar player;
  private final SpotifyPlayback spotify;
  private final Consumer<String> errors;
  private final ExecutorService commands = Executors.newSingleThreadExecutor(task -> {
    final Thread thread = new Thread(task, "musify-spotify-playback");
    thread.setDaemon(true);
    return thread;
  });
  private Session session;

  SpotifyPlaybackController(PlaybackBar player, SpotifyPlayback spotify, Consumer<String> errors) {
    this.player = player;
    this.spotify = spotify;
    this.errors = errors;
  }

  void playCurrent() {
    final Song song = player.currentSong();
    if (song == null) {
      return;
    }
    final Session started = new Session();
    player.attachVideo(started);
    session = started;
    started.polling.start();
    started.run(() -> {
      final long finished = spotify.state().finished;
      final String track = spotify.play(song);
      SwingUtilities.invokeLater(() -> {
        if (session == started) {
          started.track = track;
          started.finished = finished;
        }
      });
    });
  }

  void close() {
    player.detachVideo();
    commands.execute(spotify::close);
  }

  private final class Session implements PlaybackBar.Video {
    private final Timer polling = new Timer(300, event -> update());
    private String track = "";
    private long finished;
    private boolean playing;
    private long lastSeek;
    private int waiting;
    private volatile boolean stopped;

    private void update() {
      if (track.isEmpty()) {
        return;
      }
      final SpotifyPlayback.State state = spotify.state();
      if (!state.error.isBlank()) {
        polling.stop();
        showError(state.error);
      } else if (track.equals(state.track)) {
        waiting = 0;
        playing = state.playing;
        player.updateVideoPosition(this, state.seconds, state.duration, playing);
        if (state.finished > finished) {
          finished = state.finished;
          if (lastSeek == 0 || System.nanoTime() - lastSeek > TimeUnit.SECONDS.toNanos(2)) {
            player.videoEnded(this);
          }
        }
      } else if (++waiting == 45) {
        polling.stop();
        showError("Spotify did not start this track.");
      }
    }

    void run(PlayerCommand command) {
      commands.execute(() -> {
        if (!stopped) {
          try {
            command.execute();
          } catch (IOException exception) {
            SwingUtilities.invokeLater(() -> {
              if (track.isEmpty()) {
                polling.stop();
              }
              showError(exception.getMessage());
            });
          }
        }
      });
    }

    private void showError(String message) {
      if (session == this) {
        errors.accept(message);
      }
    }

    @Override
    public void seek(int seconds) {
      lastSeek = System.nanoTime();
      run(() -> spotify.seek(seconds));
    }

    @Override
    public void toggle() {
      final boolean resume = !playing;
      run(() -> spotify.setPlaying(resume));
    }

    @Override
    public void stop() {
      stopped = true;
      polling.stop();
      session = null;
      commands.execute(() -> {
        try {
          spotify.setPlaying(false);
        } catch (IOException ignored) {
          spotify.close();
        }
      });
    }
  }

  @FunctionalInterface
  private interface PlayerCommand {
    void execute() throws IOException;
  }
}
