package view;

import entity.Song;
import java.awt.BorderLayout;
import java.awt.Font;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import use_case.spotify.SpotifyPlayback;

final class SpotifyPlaybackPanel extends JPanel {
  private final JLabel status = LibraryStyle.label("", 12, Font.PLAIN, LibraryStyle.MUTED);
  private final PlaybackBar player;
  private final SpotifyPlayback spotify;
  private final ExecutorService commands = Executors.newSingleThreadExecutor(task -> {
    final Thread thread = new Thread(task, "musify-spotify-playback");
    thread.setDaemon(true);
    return thread;
  });
  private Session session;

  SpotifyPlaybackPanel(PlaybackBar player, SpotifyPlayback spotify) {
    super(new BorderLayout());
    this.player = player;
    this.spotify = spotify;
    setBackground(LibraryStyle.SURFACE);
    setBorder(BorderFactory.createEmptyBorder(14, 12, 14, 12));
    add(LibraryStyle.label("Spotify", 14, Font.BOLD, LibraryStyle.TEXT), BorderLayout.NORTH);
    add(status, BorderLayout.CENTER);
  }

  void playCurrent() {
    final Song song = player.currentSong();
    if (song == null) {
      return;
    }
    final Session started = new Session();
    player.attachVideo(started);
    session = started;
    status.setText("Connecting to Spotify player…");
    started.polling.start();
    started.run(() -> {
      final long finished = spotify.state().finished;
      final String track = spotify.play(song);
      SwingUtilities.invokeLater(() -> {
        if (session == started) {
          started.track = track;
          started.finished = finished;
          status.setText("Starting playback…");
        }
      });
    });
  }

  void close() {
    player.detachVideo();
    commands.execute(spotify::close);
    status.setText("");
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
        showError(state.error);
      } else if (track.equals(state.track)) {
        status.setText("");
        playing = state.playing;
        player.updateVideoPosition(this, state.seconds, state.duration, playing);
        if (state.finished > finished) {
          finished = state.finished;
          if (lastSeek == 0 || System.nanoTime() - lastSeek > TimeUnit.SECONDS.toNanos(2)) {
            player.videoEnded(this);
          }
        }
      } else if (++waiting == 45) {
        showError("Spotify did not start this track.");
      }
    }

    void run(PlayerCommand command) {
      commands.execute(() -> {
        if (!stopped) {
          try {
            command.execute();
          } catch (IOException exception) {
            SwingUtilities.invokeLater(() -> showError(exception.getMessage()));
          }
        }
      });
    }

    private void showError(String message) {
      if (session == this) {
        polling.stop();
        status.setText("<html>" + message + "</html>");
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
