package app;

import data_access.spotify.SpotifySession;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

final class SpotifySettings {
  final String clientId;
  final String redirectUri;

  private SpotifySettings(String clientId, String redirectUri) {
    this.clientId = clientId.trim();
    this.redirectUri = redirectUri.trim();
  }

  static SpotifySettings load(Path storage) {
    final Properties local = new Properties();
    final Path file = storage.resolve("spotify.properties");
    if (Files.isRegularFile(file)) {
      try (InputStream input = Files.newInputStream(file)) {
        local.load(input);
      } catch (IOException | IllegalArgumentException exception) {
        local.clear();
      }
    }
    final String clientId = System.getProperty("musify.spotify.clientId",
        System.getenv().getOrDefault("SPOTIFY_CLIENT_ID", local.getProperty("clientId", "")));
    final String redirectUri = System.getProperty("musify.spotify.redirectUri",
        local.getProperty("redirectUri", SpotifySession.REDIRECT_URI));
    return new SpotifySettings(clientId.isBlank() ? bundledClientId() : clientId, redirectUri);
  }

  private static String bundledClientId() {
    try (InputStream resource = SpotifySettings.class.getResourceAsStream("/spotify/client-id.txt")) {
      return resource == null ? "" : new String(resource.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException exception) {
      return "";
    }
  }
}
