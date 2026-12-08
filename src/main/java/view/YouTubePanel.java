package view;

import static view.LibraryStyle.*;
import static util.YouTubeLink.videoId;

import com.sun.net.httpserver.HttpServer;
import entity.Song;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Desktop;
import java.awt.Font;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.concurrent.ExecutionException;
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
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import org.json.JSONObject;

final class YouTubePanel extends JPanel {
  private static final String RECORDING_PREFIX = "musicbrainz:";
  private static final int LOAD_TIMEOUT_POLLS = 80;
  private final PlaybackBar player;
  private final RecordingLinks recordingLinks;
  private SwingWorker<String, Void> lookup;
  private final JTextField link = new JTextField();
  private final JLabel status = label("Paste a YouTube link for the current song.",
      12, Font.PLAIN, MUTED);
  private Session session;

  YouTubePanel(PlaybackBar player, RecordingLinks recordingLinks) {
    super(new BorderLayout(0, 10));
    this.player = player;
    this.recordingLinks = recordingLinks;
    setBackground(SURFACE);
    setBorder(BorderFactory.createEmptyBorder(10, 8, 8, 8));
    final JPanel header = panel(new BorderLayout(0, 8), SURFACE);
    header.add(label("YouTube", 14, Font.BOLD, TEXT), BorderLayout.NORTH);
    final JPanel controls = panel(new BorderLayout(6, 0), SURFACE);
    link.getAccessibleContext().setAccessibleName("YouTube video URL");
    final JButton load = button("Load", SELECTED, TEXT);
    load.addActionListener(event -> loadVideo());
    link.addActionListener(event -> loadVideo());
    controls.add(link, BorderLayout.CENTER);
    controls.add(load, BorderLayout.EAST);
    header.add(controls, BorderLayout.CENTER);
    final JButton open = button("Open on YouTube", CANVAS, TEXT);
    open.addActionListener(event -> openOnYouTube());
    header.add(open, BorderLayout.SOUTH);
    add(header, BorderLayout.NORTH);
    add(status, BorderLayout.SOUTH);
  }

  private void openOnYouTube() {
    final String id = videoId(link.getText().trim());
    if (id == null || !Desktop.isDesktopSupported()) {
      status.setText("Enter a YouTube video link first.");
      return;
    }
    try {
      player.detachVideo();
      Desktop.getDesktop().browse(URI.create("https://www.youtube.com/watch?v=" + id));
    } catch (IOException | UnsupportedOperationException exception) {
      status.setText("Could not open the browser.");
    }
  }

  void findVideo() {
    cancelLookup();
    link.setText("");
    final Song song = player.currentSong();
    if (song == null) {
      status.setText("Select a song first.");
      return;
    }
    if (!song.getId().startsWith(RECORDING_PREFIX)) {
      status.setText("Paste a YouTube link for this song.");
      return;
    }
    status.setText("Checking MusicBrainz for a video…");
    final String recordingId = song.getId().substring(RECORDING_PREFIX.length());
    lookup = new SwingWorker<String, Void>() {
      @Override
      protected String doInBackground() throws IOException {
        for (String candidate : recordingLinks.lookup(recordingId)) {
          final String id = videoId(candidate);
          if (id != null) {
            return id;
          }
        }
        return null;
      }

      @Override
      protected void done() {
        if (lookup != this || player.currentSong() != song) {
          return;
        }
        lookup = null;
        try {
          final String id = get();
          if (id == null) {
            status.setText("No linked video. Paste a YouTube link.");
          } else {
            link.setText("https://www.youtube.com/watch?v=" + id);
            loadVideo();
          }
        } catch (InterruptedException exception) {
          Thread.currentThread().interrupt();
        } catch (ExecutionException exception) {
          status.setText("MusicBrainz unavailable. Paste a link.");
        }
      }
    };
    lookup.execute();
  }

  void cancelLookup() {
    if (lookup != null) {
      final SwingWorker<String, Void> previous = lookup;
      lookup = null;
      previous.cancel(true);
    }
  }

  private void loadVideo() {
    if (player.currentSong() == null) {
      status.setText("Select a song first.");
      return;
    }
    final String id = videoId(link.getText().trim());
    if (id == null) {
      status.setText("Enter a YouTube video link.");
      return;
    }
    cancelLookup();
    player.detachVideo();
    try {
      final JFXPanel browser = new JFXPanel();
      final HttpServer server = servePlayer();
      session = new Session(browser, server);
      add(browser, BorderLayout.CENTER);
      browser.setPreferredSize(new Dimension(300, 200));
      revalidate();
      repaint();
      status.setText("Loading YouTube…");
      player.attachVideo(session);
      session.start(id);
    } catch (IOException | RuntimeException | LinkageError exception) {
      status.setText("The embedded browser could not start.");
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
    private WebEngine engine;
    private Timeline polling;
    private int loadingPolls;

    Session(JFXPanel browser, HttpServer server) {
      this.browser = browser;
      this.server = server;
    }

    void start(String id) {
      final String page = "http://127.0.0.1:" + server.getAddress().getPort()
          + "/player?video=" + id;
      Platform.runLater(() -> {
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
      if (state != null && state.optBoolean("ready")) {
        publish(state);
      } else if (state != null && !state.optString("error").isEmpty()) {
        fail(state.optString("error"));
      } else if (++loadingPolls >= LOAD_TIMEOUT_POLLS) {
        fail("YouTube did not load in the embedded browser.");
      }
    }

    private void publish(JSONObject state) {
      SwingUtilities.invokeLater(() -> {
        if (session == this) {
          final String error = state.optString("error");
          status.setText(error.isEmpty() && state.optBoolean("buffering")
              ? "Buffering…" : error);
          player.updateVideoPosition(this, state.optInt("position"), state.optInt("duration"),
              state.optBoolean("playing"));
        }
      });
    }

    private void fail(String message) {
      polling.stop();
      SwingUtilities.invokeLater(() -> {
        if (session == this) {
          player.detachVideo();
          status.setText(message);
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
      status.setText("Paste a YouTube link for the current song.");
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
