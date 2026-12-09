# Clean Architecture Example Project

This repo contains an example of how Clean Architecture might look in practice.
It is based on the typical scenario diagram from the Clean Architecture book.

The code demonstrates the structure for several use cases related to:
- user sign up
- log in, and
- updating the user password.

Please see [LAB_INSTRUCTIONS.md](LAB_INSTRUCTIONS.md) for the lab instructions related to this repo.

## Run Musify with Spotify

1. Install Java 11 or later and Google Chrome.
2. Open this Maven project in IntelliJ and run `app.Main`. Sign in to Musify and click
   **Connect Spotify**. The shared Spotify app is configured in `src/main/resources/spotify/settings.properties`.
   Development-mode users must be added under **User Management** in the
   [Spotify Developer Dashboard](https://developer.spotify.com/dashboard). Full playback requires
   Spotify Premium.
3. Finish Spotify sign-in in your browser and return to Musify. Selecting **Play** on a track
   starts Spotify's official player in a background Chrome process. The playback bar controls and
   displays real Spotify playback. `MUSIFY_CHROME_PATH` can point to a custom Chrome executable.

Musify uses Spotify for songs, albums, suggestions, and playback. Your Musify playlists stay local.
Spotify sign-in is session-only and tokens are discarded when you disconnect or quit. The shared
settings contain only the public Client ID and registered callback. To use a different Spotify app,
override both in `~/.musify/spotify.properties` using `clientId` and `redirectUri`.
