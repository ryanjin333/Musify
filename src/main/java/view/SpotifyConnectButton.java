package view;

import java.awt.Component;
import java.awt.Desktop;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import use_case.spotify.SpotifyConnection;

final class SpotifyConnectButton {
  private final SpotifyConnection connection;
  private final JButton button = LibraryStyle.button("Connect Spotify", LibraryStyle.SELECTED,
      LibraryStyle.SIDEBAR_TEXT);
  private final Component parent;
  private final Runnable updated;
  private String clientId;
  private SwingWorker<Void, Void> signIn;

  SpotifyConnectButton(Component parent, SpotifyConnection connection, String clientId,
      Runnable updated) {
    this.parent = parent;
    this.connection = connection;
    this.clientId = clientId;
    this.updated = updated;
    button.addActionListener(event -> toggle());
  }

  JButton component() {
    return button;
  }

  void disconnect() {
    if (signIn != null) {
      signIn.cancel(true);
      signIn = null;
    }
    connection.disconnect();
    refresh();
  }

  private void toggle() {
    if (connection.isConnected()) {
      disconnect();
      updated.run();
      return;
    }
    if (clientId.isBlank()) {
      final String value = JOptionPane.showInputDialog(parent, "Spotify Client ID",
          "Connect Spotify", JOptionPane.PLAIN_MESSAGE);
      if (value == null || value.isBlank()) {
        return;
      }
      clientId = value.trim();
    }
    signIn = new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() throws IOException {
        connection.connect(clientId, uri -> {
          try {
            Desktop.getDesktop().browse(uri);
          } catch (UnsupportedOperationException | SecurityException exception) {
            throw new IOException("Musify could not open the Spotify sign-in page.", exception);
          }
        });
        return null;
      }

      @Override
      protected void done() {
        if (signIn != this) {
          return;
        }
        signIn = null;
        try {
          get();
        } catch (InterruptedException exception) {
          Thread.currentThread().interrupt();
        } catch (ExecutionException exception) {
          clientId = "";
          JOptionPane.showMessageDialog(parent, exception.getCause().getMessage());
        }
        refresh();
        updated.run();
      }
    };
    refresh();
    signIn.execute();
  }

  private void refresh() {
    button.setEnabled(signIn == null);
    button.setText(signIn != null ? "Connecting Spotify…"
        : connection.isConnected() ? "Disconnect Spotify" : "Connect Spotify");
  }

}
