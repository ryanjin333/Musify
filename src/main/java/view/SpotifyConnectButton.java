package view;

import java.awt.Component;
import java.awt.Desktop;
import java.awt.GridLayout;
import java.io.IOException;
import java.net.URI;
import java.util.concurrent.ExecutionException;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import use_case.spotify.SpotifyConnection;

final class SpotifyConnectButton {
  private final SpotifyConnection connection;
  private final JButton button = LibraryStyle.button("Connect Spotify", LibraryStyle.SELECTED,
      LibraryStyle.SIDEBAR_TEXT);
  private final Component parent;
  private final Runnable updated;
  private final String redirectUri;
  private String clientId;
  private SwingWorker<Void, Void> signIn;
  private JMenuItem disconnectControl;

  SpotifyConnectButton(Component parent, SpotifyConnection connection, String clientId, String redirectUri,
      Runnable updated) {
    this.parent = parent;
    this.connection = connection;
    this.clientId = clientId;
    this.redirectUri = redirectUri;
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
      final String value = promptForClientId();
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

  private String promptForClientId() {
    final JPanel guide = new JPanel(new GridLayout(0, 1, 0, 6));
    final JButton dashboard = new JButton("Open Spotify Developer Dashboard");
    dashboard.addActionListener(event -> {
      try {
        Desktop.getDesktop().browse(URI.create("https://developer.spotify.com/dashboard"));
      } catch (IOException | UnsupportedOperationException | SecurityException exception) {
        JOptionPane.showMessageDialog(parent, "Open developer.spotify.com/dashboard in your browser.");
      }
    });
    guide.add(new JLabel("1. Sign in with Spotify Premium and choose Create app."));
    guide.add(dashboard);
    final JTextField redirect = new JTextField(redirectUri);
    redirect.setEditable(false);
    final JLabel redirectLabel = new JLabel("2. Add this Redirect URI, select Web API, and save.");
    redirectLabel.setLabelFor(redirect);
    guide.add(redirectLabel);
    guide.add(redirect);
    final JTextField id = new JTextField(32);
    final JLabel idLabel = new JLabel("3. Copy the Client ID from your app and paste it here.");
    idLabel.setLabelFor(id);
    guide.add(idLabel);
    guide.add(id);
    final int choice = JOptionPane.showOptionDialog(parent, guide, "Set up Spotify",
        JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE, null,
        new String[]{"Connect", "Cancel"}, "Connect");
    return choice == JOptionPane.OK_OPTION ? id.getText() : null;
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
