package app;

import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class SpotifySettingsTest {
  @Test
  void shipsWithoutSharedSpotifySettings() {
    assertNull(SpotifySettings.class.getResource("/spotify/settings.properties"));
  }
}
