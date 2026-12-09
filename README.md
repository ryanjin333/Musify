# Musify — Group 15

**CSC207, Fall 2026 — University of Toronto**  
**Team members:** Wenhan Deng (Kevin) and Ryan Jin

## Project Domain

This project involves music discovery, playback, and playlist management.

We wanted to develop a local app where users can discover songs and albums, organize their own music libraries and go through their playlists without losing their changes when they close the app. Musify provides a desktop interface for managing playlists, discovering music through search and suggestions, and controlling playback and search results retrieval through Spotify.

## User Stories

- As a user, I want to have my own account and create, rename, delete and switch between playlists, so I can organize my music and access my library again later. (Ryan)  
- As a user, I want to discover songs and albums by searching or browsing suggestions based on my playlists or recent listening activity, so that I can add music I like to my playlists. (Both)  
- As a user, I want to shuffle and repeat songs or the playlist during live playback without changing the saved order of the playlists, so that I can vary my listening experience. (Kevin)

## Use Cases

The primary actor for each use case is the user. All library and playback use cases require the user to be logged into Musify. Operations on an existing playlist require that playlist to be selected and opened in the GUI. Controlling playback requires a song to be selected from a playlist. Online music discovery and actual playback require a connected Spotify account.

| Use case | Main success scenario and postcondition | Alternative flow |
| :---- | :---- | :---- |
| Sign up / log in | The user enters their credentials. A new account is created or an existing account is authenticated, and the user's library is loaded upon login. | Invalid credentials or an existing username result in an error. |
| Manage account | The user changes their password or logs out. The updated password is saved or the session is cleared. | Invalid input is rejected. |
| Manage playlists | The user creates, selects, renames or deletes a playlist. The library reflects the changes, which are saved where applicable. | Invalid names or missing playlists are handled by displaying an error (message). |
| Discover songs | The user opens Add song and searches by title, artist or both, or browses suggested songs. Matching or recommended songs are displayed for selection. | No matches produce an empty result; retrieval failures display an error. Suggestions fall back to the user’s recent top tracks when playlist-based suggestions are unavailable. |
| Discover albums | The user searches for an album, selects a matching release and opens its track list. The tracks are displayed for selection. | No matches or retrieval failures are shown without modifying the playlist. |
| Add / remove songs | The user adds a discovered song to the selected playlist or removes an existing song. The updated track list is saved. | A song with an ID already in the playlist is rejected; a missing song cannot be removed. |
| Shuffle / repeat | The user selects a song and toggles shuffle or cycles the repeat mode. The playback queue follows the chosen mode while the saved track order remains unchanged. | Shuffle is unavailable for a new queue with fewer than two tracks. Repeat requires a song to be selected and loaded into the playback bar. |
| Control playback | The user connects Spotify, selects a track to play, pauses, seeks or navigates to another track using Musify’s playback bar. | If Spotify is disconnected, the track cannot be matched or playback fails, the user is notified. Spotify Premium is required for actual playback. |

## MVP

Our core functionality and respective leads are:

| Feature / use case | Lead |
| :---- | :---- |
| Account creation, login, logout, password changes | Ryan Jin |
| Playlist creation, deletion, renaming, selection, adding and removing songs | Ryan Jin |
| Song search and album discovery / track retrieval | Wenhan Deng (Kevin) |
| Shuffle and repeat implementation | Wenhan Deng (Kevin) |
| Song suggestions and final Spotify integration | Mixed |

Account information, the current session and each user's playlists are saved locally under `~/.musify/`. Accounts are stored in CSV, while playlists and their ordered song metadata are stored in individual JSON files. This allows the library to be restored upon restarting Musify. Shuffle and repeat settings are session-local. Account passwords are stored in plaintext in this course prototype, so we suggest using demo credentials for Musify accounts only. Spotify sign-in is separate, and its access and refresh tokens are kept in memory rather than persisted with the local account or playlist data.

**Update:** Following our presentation and demo, we continued working on music discovery and playback since during the demo we encountered live failed requests with MusicBrainz, something we knew in advance. Due to these issues and the additional difficulties we had with embedding the YouTube playback, we shifted to Spotify in [PR \#14](https://github.com/ryanjin333/Musify/pull/14). This shift also replaced MusicBrainz and ListenBrainz as our music discovery sources. We can confirm that the submitted presentation on markus still reflects the implementation at the time of the demo, though the repository and updated UML diagrams would reflect the final Spotify-based implementation. Our original user stories and core playlist, persistence, shuffle and repeat functionality remain unchanged.

## Entities for our Domain

| Entity | Instance variables | Relevant methods |
| :---- | :---- | :---- |
| `User` | `name`, `password` | `getName()`, `getPassword()` |
| `Playlist` | `id`, `name`, `tracks` | `getId()`, `getName()`, `getTracks()`, `withName()`, `withTracks()` |
| `Song` | `id`, `title`, `artist`, `album`, `durationSeconds`, `artwork`, `releaseYear` | Getters for each field, including `getReleaseYear()` |
| `Album` | `id`, `title`, `artist`, `releaseDate`, `country`, `artwork` | Getters for each field |

A playlist contains an ordered collection of songs. An album represents a particular catalog release whose tracks can be retrieved separately. Playlist ownership is associated with the username in the storage layer rather than a collection inside the `User` entity.

See our [domain entity diagram](./plantuml/domain-entities.puml) and [other UML diagrams](./plantuml/), including [Clean Architecture](./plantuml/overall-clean-architecture.puml), [song search](./plantuml/search-class.puml), [album discovery](./plantuml/album-search-class.puml), [shuffle](./plantuml/shuffle-class.puml), the [album track caching proxy](./plantuml/album-tracks-caching-proxy.puml) and [Spotify authentication and playback](./plantuml/spotify-playback-sequence.puml).

## API Usage

- [Spotify Web API](https://developer.spotify.com/documentation/web-api): retrieves songs, albums, track lists, durations, release dates and artwork. Suggestions are based on artists in the selected playlist, with the user's recent top tracks as a fallback. We use OAuth 2.0 Authorization Code with PKCE to authorize requests without requiring a Client Secret. Album track retrieval retains our caching proxy. The integration includes automated tests for authorization, token refresh, search and paginated album track retrieval using controlled HTTP responses.  
- [Spotify Web Playback SDK](https://developer.spotify.com/documentation/web-playback-sdk): enables actual playback through Spotify's player running in a background Chrome process, while playback controls and progress are displayed in Musify. Users need a Spotify Premium account, their own Spotify developer app Client ID and authorization as described below. Playback and online discovery depend on Spotify's availability, account permissions and track availability.

Prior to the switch to Spotify, we used [MusicBrainz](https://musicbrainz.org/doc/MusicBrainz_API) for song and album metadata, [ListenBrainz](https://listenbrainz.readthedocs.io/en/latest/) for suggestions and ranking, and [Cover Art Archive](https://musicbrainz.org/doc/Cover_Art_Archive/API) for artwork. Live MusicBrainz searches, album track retrieval and artwork were successfully tested during development. We also attempted playback through the [YouTube IFrame Player API](https://developers.google.com/youtube/iframe_api_reference), but embedding restrictions and inconsistent playback led us to replace these integrations with Spotify. Note that these are historical integrations, not dependencies still required to run the final version.

## Running Musify

1. Install Java 11 or later (JDK 17 or 21 is also suitable) and Google Chrome. Clone this repository and open it in IntelliJ IDEA as a Maven project, then reload the dependencies from `pom.xml`.  
2. Run `src/main/java/app/Main.java` (`app.Main`), then sign up or log in to Musify. Click **Connect Spotify** to open the setup guide.  
3. Sign in to the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard) with your Spotify Premium account and choose **Create app**. Enter a name and description, add `http://127.0.0.1:8888/callback` under **Redirect URIs**, select **Web API**, accept the developer terms and save.  
4. Copy the **Client ID** from the app overview and paste it into Musify. Click **Connect** and authorize Musify using the Spotify account that created the developer app. Return to Musify after authorization.  
5. Select or create a playlist, then click **Add song** to access Suggested, Songs and Albums. Select **Play** on a track to start Spotify playback, which is controlled through the bottom playback bar. An internet connection is required for discovery, artwork and actual playback.

Spotify playlists are not modified by Musify; our playlists remain local. Spotify sign-in is session-only and tokens are discarded when you disconnect or quit. To prefill your own Client ID, set `clientId` in `~/.musify/spotify.properties`. If you registered a different loopback callback, set `redirectUri` in the same file. If Chrome is installed in a nonstandard location, set `MUSIFY_CHROME_PATH` to the Chrome executable.

Ran the automated tests with `mvn clean test` and specific testing via Intellij’s built in run current file function. Probing was used during older development when MusicBrainz was a main API. We used the [course Checkstyle configuration](./checkstyle/google_checks.xml); [PR \#8](https://github.com/ryanjin333/Musify/pull/8) documents the cleanup process from 2,806 to 406 findings and 115 passing tests at that checkpoint. Subsequent PRs changed the implementation and test suite, so these figures reflect the earlier cleanup rather than a final measurement.

Musify was developed from the course's Clean Architecture starter project ([lab instructions](./LAB_INSTRUCTIONS.md)). See also our [team contract](./TeamContract.md).