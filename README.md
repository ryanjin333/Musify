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
   **Connect Spotify** to open the setup guide.
3. Sign in to the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard) with
   your Spotify Premium account and choose **Create app**. Enter a name and description,
   add `http://127.0.0.1:8888/callback` under **Redirect URIs**, select **Web API**,
   accept the developer terms, and save.
4. Copy the **Client ID** from the app overview and paste it into Musify. Click **Connect**
   and authorize Musify using the Spotify account that created the developer app.
5. Return to Musify and select **Play** on a track. This
   starts Spotify's official player in a background Chrome process. The playback bar controls and
   displays real Spotify playback. `MUSIFY_CHROME_PATH` can point to a custom Chrome executable.

Musify uses Spotify for songs, albums, suggestions, and playback. Your Musify playlists stay local.
Spotify sign-in is session-only and tokens are discarded when you disconnect or quit.
To prefill your own Client ID, set `clientId` in `~/.musify/spotify.properties`.
If you registered a different loopback callback, set `redirectUri` in the same file.
