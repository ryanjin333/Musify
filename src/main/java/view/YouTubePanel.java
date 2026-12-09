package view;

import static view.LibraryStyle.*;
import static util.YouTubeLink.videoId;

import com.sun.net.httpserver.HttpServer;
import entity.Song;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.embed.swing.JFXPanel;
import javafx.scene.Scene;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.util.Duration;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import org.json.JSONObject;

final class YouTubePanel extends JPanel {
  private static final int LOAD_TIMEOUT_POLLS = 80;
  private final PlaybackBar player;
  private final RecordingLinks recordingLinks;
  private SwingWorker<List<String>, Void> lookup;
  private final JLabel status = label("", 12, Font.PLAIN, MUTED);
  private final JButton openOnYouTube = button("Open on YouTube", SELECTED, TEXT);
  private URI watchTarget;
  private Session session;

  YouTubePanel(PlaybackBar player, RecordingLinks recordingLinks) {
    super(new BorderLayout(0, 10));
    this.player = player;
    this.recordingLinks = recordingLinks;
    setBackground(SURFACE);
    setBorder(BorderFactory.createEmptyBorder(10, 8, 8, 8));
    final JPanel footer = new JPanel(new BorderLayout(0, 6));
    footer.setOpaque(false);
    footer.add(status, BorderLayout.CENTER);
    footer.add(openOnYouTube, BorderLayout.SOUTH);
    add(footer, BorderLayout.SOUTH);
    openOnYouTube.setVisible(false);
    openOnYouTube.addActionListener(event -> openVideoInBrowser());
  }

  void findVideo() {
    cancelLookup();
    watchTarget = null;
    openOnYouTube.setVisible(false);
    final Song song = player.currentSong();
    if (song == null) {
      status.setText("Select a song first.");
      return;
    }
    player.prepareVideoPlayback();
    status.setText("Finding video…");
    lookup = new SwingWorker<List<String>, Void>() {
      @Override
      protected List<String> doInBackground() throws IOException {
        return recordingLinks.lookup(song).stream()
            .map(candidate -> videoId(candidate))
            .filter(Objects::nonNull)
            .distinct()
            .collect(Collectors.toList());
      }

      @Override
      protected void done() {
        if (lookup != this || player.currentSong() != song) {
          return;
        }
        lookup = null;
        try {
          final Iterator<String> videos = get().iterator();
          if (!videos.hasNext()) {
            status.setText("No video found for this song.");
          } else {
            final String firstVideo = videos.next();
            watchTarget = URI.create("https://www.youtube.com/watch?v=" + firstVideo);
            loadVideo(firstVideo, videos, 0);
          }
        } catch (InterruptedException exception) {
          Thread.currentThread().interrupt();
        } catch (ExecutionException exception) {
          status.setText("Could not look up this song.");
        }
      }
    };
    lookup.execute();
  }

  void cancelLookup() {
    if (lookup != null) {
      final SwingWorker<List<String>, Void> previous = lookup;
      lookup = null;
      previous.cancel(true);
    }
  }

  private void loadVideo(String video, Iterator<String> alternatives, int position) {
    cancelLookup();
    player.detachVideo();
    try {
      final JFXPanel browser = new JFXPanel();
      final HttpServer server = servePlayer();
      session = new Session(browser, server, alternatives);
      add(browser, BorderLayout.CENTER);
      browser.setPreferredSize(new Dimension(300, 200));
      revalidate();
      repaint();
      status.setText("Loading video…");
      player.attachVideo(session);
      session.start(video, position);
    } catch (IOException | RuntimeException | LinkageError exception) {
      showUnavailable("The embedded browser could not start.");
    }
  }

  private void showUnavailable(String message) {
    status.setText(message);
    openOnYouTube.setVisible(watchTarget != null);
  }

  private void openVideoInBrowser() {
    if (watchTarget != null) {
      try {
        Desktop.getDesktop().browse(watchTarget);
      } catch (IOException | UnsupportedOperationException | SecurityException exception) {
        status.setText("Could not open your browser.");
      }
    }
  }

  private static HttpServer servePlayer() throws IOException {
    final byte[] page;
    try (InputStream stream = YouTubePanel.class.getResourceAsStream("youtube-player.html")) {
      if (stream == null) {
        throw new IOException("Missing YouTube embed page");
      }
      page = stream.readAllBytes();
    }
    final HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/player", exchange -> {
      try {
        if (!"GET".equals(exchange.getRequestMethod())
            || !"/player".equals(exchange.getRequestURI().getPath())) {
          exchange.sendResponseHeaders(404, -1);
          return;
        }
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        exchange.getResponseHeaders().set("Referrer-Policy", "strict-origin-when-cross-origin");
        exchange.sendResponseHeaders(200, page.length);
        exchange.getResponseBody().write(page);
      } finally {
        exchange.close();
      }
    });
    server.start();
    return server;
  }

  private final class Session implements PlaybackBar.Video {
    private final JFXPanel browser;
    private final HttpServer server;
    private final Iterator<String> alternatives;
    private WebEngine engine;
    private Timeline polling;
    private int loadingPolls;

    Session(JFXPanel browser, HttpServer server, Iterator<String> alternatives) {
      this.browser = browser;
      this.server = server;
      this.alternatives = alternatives;
    }

    void start(String id, int position) {
      final String page = "http://127.0.0.1:" + server.getAddress().getPort()
          + "/player?video=" + id + "&start=" + position;
      Platform.runLater(() -> {
        Platform.setImplicitExit(false);
        final WebView view = new WebView();
        view.setContextMenuEnabled(false);
        browser.setScene(new Scene(view));
        engine = view.getEngine();
        engine.load(page);
        polling = new Timeline(new KeyFrame(Duration.millis(250), event -> poll(page)));
        polling.setCycleCount(Timeline.INDEFINITE);
        polling.play();
      });
    }

    private void poll(String page) {
      JSONObject state = null;
      if (page.equals(engine.getLocation())) {
        try {
          state = new JSONObject((String) engine.executeScript(
              "typeof snapshot === 'function' ? snapshot() : '{}'"));
        } catch (RuntimeException ignored) {
          // The embed may still be loading.
        }
      }
      if (state != null && state.optBoolean("failed")) {
        fail(state.optString("error"), Math.max(0, state.optInt("position")));
      } else if (state != null && state.optBoolean("ready")) {
        publish(state);
      } else if (++loadingPolls >= LOAD_TIMEOUT_POLLS) {
        fail("The video did not load.", 0);
      }
    }

    private void publish(JSONObject state) {
      SwingUtilities.invokeLater(() -> {
        if (session == this) {
          final String error = state.optString("error");
          if (!error.isEmpty()) {
            status.setText(error);
          } else {
            status.setText(state.optBoolean("buffering") ? "Buffering…" : "");
          }
          player.updateVideoPosition(this, state.optInt("position"), state.optInt("duration"),
              state.optBoolean("playing"));
          if (state.optBoolean("ended")) {
            player.videoEnded(this);
          }
        }
      });
    }

    private void fail(String message, int position) {
      polling.stop();
      SwingUtilities.invokeLater(() -> {
        if (session == this) {
          if (alternatives.hasNext()) {
            loadVideo(alternatives.next(), alternatives, position);
          } else {
            player.detachVideo();
            showUnavailable(message);
          }
        }
      });
    }

    @Override
    public void seek(int seconds) {
      runCommand("seek(" + seconds + ")");
    }

    @Override
    public void toggle() {
      runCommand("toggle()");
    }

    private void runCommand(String command) {
      Platform.runLater(() -> {
        try {
          engine.executeScript(command);
        } catch (RuntimeException ignored) {
          // The page can unload between a Swing event and the queued command.
        }
      });
    }

    @Override
    public void stop() {
      session = null;
      remove(browser);
      revalidate();
      repaint();
      status.setText("");
      Platform.runLater(() -> {
        if (polling != null) {
          polling.stop();
        }
        if (engine != null) {
          engine.load(null);
        }
        browser.setScene(null);
        server.stop(0);
      });
    }
  }
}
