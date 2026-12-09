package view;

import java.awt.Component;
import java.awt.Desktop;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import javax.swing.JButton;
import javax.swing.JMenuItem;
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
  private JMenuItem disconnectControl;

  SpotifyConnectButton(Component parent, SpotifyConnection connection, String clientId,
      Runnable updated) {
    this.parent = parent;
    this.connection = connection;
    this.clientId = clientId;
    this.updated = updated;
    button.addActionListener(event -> connect());
  }

  JButton component() {
    return button;
  }

  void setDisconnectControl(JMenuItem disconnect) {
    disconnectControl = disconnect;
    disconnect.addActionListener(event -> {
      disconnect();
      updated.run();
    });
    refresh();
  }

  void disconnect() {
    if (signIn != null) {
      signIn.cancel(true);
      signIn = null;
    }
    connection.disconnect();
    refresh();
  }

  private void connect() {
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
    final boolean connected = connection.isConnected();
    button.setVisible(!connected);
    button.setEnabled(signIn == null);
    button.setText(signIn != null ? "Connecting Spotify…" : "Connect Spotify");
    if (disconnectControl != null) {
      disconnectControl.setVisible(connected);
    }
  }

}
