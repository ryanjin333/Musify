package use_case.spotify;

import java.io.IOException;
import java.net.URI;

public interface SpotifyConnection {
  void connect(String clientId, Browser browser) throws IOException;

  boolean isConnected();

  void disconnect();

  @FunctionalInterface
  interface Browser {
    void open(URI authorizationPage) throws IOException;
  }
}
