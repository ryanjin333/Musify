package view;

import static view.LibraryStyle.*;

import com.sun.net.httpserver.HttpServer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.regex.Pattern;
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
import org.json.JSONObject;

final class YouTubePanel extends JPanel {
  private static final Pattern VIDEO_ID = Pattern.compile("[A-Za-z0-9_-]{11}");
  private static final int LOAD_TIMEOUT_POLLS = 80;
  private final PlaybackBar player;
  private final JTextField link = new JTextField();
  private final JLabel status = label("Paste a YouTube link for the current song.",
      12, Font.PLAIN, MUTED);
  private Session session;

  YouTubePanel(PlaybackBar player) {
    super(new BorderLayout(0, 10));
    this.player = player;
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
    add(header, BorderLayout.NORTH);
    add(status, BorderLayout.SOUTH);
  }

  private void loadVideo() {
    if (!player.hasSong()) {
      status.setText("Select a song first.");
      return;
    }
    final String id = videoId(link.getText().trim());
    if (id == null) {
      status.setText("Enter a YouTube video link.");
      return;
    }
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

  static String videoId(String input) {
    if (VIDEO_ID.matcher(input).matches()) {
      return input;
    }
    try {
      final URI url = URI.create(input);
      if (!"https".equalsIgnoreCase(url.getScheme())) {
        return null;
      }
      final String host = url.getHost();
      final String path = url.getPath();
      if ("youtu.be".equalsIgnoreCase(host)) {
        return checkedId(path.substring(1));
      }
      if ("youtube.com".equalsIgnoreCase(host) || "www.youtube.com".equalsIgnoreCase(host)
          || "m.youtube.com".equalsIgnoreCase(host)) {
        if ("/watch".equals(path) && url.getRawQuery() != null) {
          for (String parameter : url.getRawQuery().split("&")) {
            if (parameter.startsWith("v=")) {
              return checkedId(parameter.substring(2));
            }
          }
        }
      }
    } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) {
      return null;
    }
    return null;
  }

  private static String checkedId(String candidate) {
    return VIDEO_ID.matcher(candidate).matches() ? candidate : null;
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
          status.setText(state.optString("error"));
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
