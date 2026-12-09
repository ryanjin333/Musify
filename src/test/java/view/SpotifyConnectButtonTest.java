package view;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import use_case.spotify.SpotifyConnection;

class SpotifyConnectButtonTest {
  @Test
  void keepsDisconnectInTheAccountMenuWhenSpotifyIsConnected() throws Exception {
    final AtomicBoolean connected = new AtomicBoolean(true);
    final AtomicBoolean refreshed = new AtomicBoolean(false);
    final SpotifyConnection connection = new SpotifyConnection() {
      @Override
      public void connect(String clientId, Browser browser) {
        connected.set(true);
      }

      @Override
      public boolean isConnected() {
        return connected.get();
      }

      @Override
      public void disconnect() {
        connected.set(false);
      }
    };
    SwingUtilities.invokeAndWait(() -> {
      final SpotifyConnectButton control = new SpotifyConnectButton(new JPanel(), connection, "",
          "http://127.0.0.1:8888/callback", () -> refreshed.set(true));
      final JMenuItem disconnect = new JMenuItem("Disconnect Spotify");
      control.setDisconnectControl(disconnect);
      assertFalse(control.component().isVisible());
      assertTrue(disconnect.isVisible());
      disconnect.doClick();
      assertFalse(connection.isConnected());
      assertFalse(disconnect.isVisible());
      assertTrue(control.component().isVisible());
      assertTrue(refreshed.get());
    });
  }
}
