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
2. In the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard), create a personal
   app using a Spotify Premium account. Select **Web API** and **Web Playback SDK** and register
   `http://127.0.0.1:8888/callback` as its redirect URI. Add teammates under **User Management** if
   they will sign in to your development-mode app. To configure the app for the whole team, put the
   public **Client ID** on one line in `src/main/resources/spotify/client-id.txt`. Keep Spotify
   passwords, client secrets, and OAuth tokens out of the repository.
3. Open this Maven project in IntelliJ and run `app.Main`. Sign in to Musify, then click
   **Connect Spotify**. If the project has no configured Client ID, Musify prompts for one. You can
   also set `SPOTIFY_CLIENT_ID` before launching. Musify uses PKCE and needs no client secret.
   If reusing an existing Spotify app, set the JVM option `-Dmusify.spotify.redirectUri=...` to
   its registered HTTP callback on `127.0.0.1`, including the port and path.
4. Finish Spotify sign-in in your browser and return to Musify. Selecting **Play** on a track
   starts Spotify's official player in a background Chrome process. The playback bar controls and
   displays real Spotify playback. `MUSIFY_CHROME_PATH` can point to a custom Chrome executable.

Musify uses Spotify for songs, albums, suggestions, and playback. Your Musify playlists stay local.
Spotify sign-in is session-only and tokens are discarded when you disconnect or quit.
Local app settings can also be saved in `~/.musify/spotify.properties` using `clientId` and
`redirectUri`. This file needs only the public Spotify app settings.
