package data_access;

import entity.Album;
import entity.Song;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import use_case.album.AlbumDiscoveryException;
import use_case.album.AlbumSearchDataAccessInterface;
import use_case.album.AlbumTracksDataAccessInterface;

/** Adapts MusicBrainz release search and lookup responses to Musify entities. */
public final class MusicBrainzAlbumDataAccessObject implements AlbumSearchDataAccessInterface,
    AlbumTracksDataAccessInterface {
  private final MusicBrainzClient client;
  private final Supplier<Map<String, Long>> recentListens;

  /**
   * Creates an album data source using the shared music metadata client.
   *
   * @param client the MusicBrainz client shared with recording searches
   */
  public MusicBrainzAlbumDataAccessObject(MusicBrainzClient client) {
    this(client, new ListenBrainzPopularity(ListenBrainzPopularity.Chart.ALBUMS)::quarterlyListens);
  }

  MusicBrainzAlbumDataAccessObject(MusicBrainzClient client,
      Supplier<Map<String, Long>> recentListens) {
    this.client = client;
    this.recentListens = recentListens;
  }

  @Override
  public List<Album> searchAlbums(String query, String artist) throws AlbumDiscoveryException {
    final String albumTitle = query.trim();
    try {
      if (artist == null || artist.trim().isEmpty()) {
        final String expression = "releasegroup:" + quote(albumTitle) + " AND primarytype:album";
        return searchAlbumGroups(expression, albumTitle);
      }
      final String expression = "release:" + quote(albumTitle) + " AND primarytype:album"
          + " AND artist:" + quote(artist.trim());
      final JSONObject response = client.searchReleases(expression);
      return readAlbums(response.getJSONArray("releases"));
    } catch (IOException | JSONException exception) {
      final List<Album> local = SampleSongs.searchAlbums(albumTitle, artist);
      if (!local.isEmpty() && !Thread.currentThread().isInterrupted()) {
        return local;
      }
      throw new AlbumDiscoveryException(exception);
    }
  }

  private List<Album> includeLocalAlbums(List<Album> results, String title, String artist) {
    final List<Album> albums = new ArrayList<>();
    for (Album local : SampleSongs.searchAlbums(title, artist)) {
      if (results.stream().noneMatch(album -> album.getTitle().equalsIgnoreCase(local.getTitle())
          && album.getArtist().equalsIgnoreCase(local.getArtist()))) {
        albums.add(local);
      }
    }
    albums.addAll(results);
    return albums;
  }

  private List<Album> searchAlbumGroups(String expression, String albumTitle) throws IOException {
    try {
      return readAlbumGroups(client.searchReleaseGroups(expression)
          .getJSONArray("release-groups"), albumTitle);
    } catch (IOException exception) {
      if (Thread.currentThread().isInterrupted()) {
        throw exception;
      }
      final JSONArray groups = client.searchReleaseGroups("releasegroup:" + quote(albumTitle))
          .getJSONArray("release-groups");
      final JSONArray albums = new JSONArray();
      for (int index = 0; index < groups.length(); index++) {
        final JSONObject group = groups.optJSONObject(index);
        if (group != null && "Album".equalsIgnoreCase(group.optString("primary-type"))) {
          albums.put(group);
        }
      }
      return includeLocalAlbums(readAlbumGroups(albums, albumTitle), albumTitle, null);
    }
  }

  private List<Album> readAlbumGroups(JSONArray groups, String query) {
    final Map<Album, String> albumGroups = new LinkedHashMap<>();
    for (int i = 0; i < groups.length(); i++) {
      final JSONObject group = groups.optJSONObject(i);
      if (group != null) {
        final String title = MusicBrainzMetadata.text(group, "title");
        final String editionId = preferredEdition(group.optJSONArray("releases"), title);
        if (!title.isEmpty() && !editionId.isEmpty()) {
          final Album album = new Album(editionId, title,
              MusicBrainzMetadata.artistName(group.optJSONArray("artist-credit")),
              MusicBrainzMetadata.text(group, "first-release-date"), "",
              MusicBrainzMetadata.artworkForRelease(editionId));
          albumGroups.put(album, MusicBrainzMetadata.text(group, "id"));
        }
      }
    }
    if (!groups.isEmpty() && albumGroups.isEmpty()) {
      throw new JSONException("No valid album metadata in the response.");
    }
    final List<Album> albums = new ArrayList<>(albumGroups.keySet());
    if (albums.size() > 1) {
      final Map<String, Long> listens = recentListens.get();
      albums.sort(Comparator.<Album, Boolean>comparing(
          album -> !album.getTitle().equalsIgnoreCase(query))
          .thenComparing(Comparator.comparingLong(
              (Album album) -> listens.getOrDefault(albumGroups.get(album), 0L)).reversed()));
    }
    return albums;
  }

  private String preferredEdition(JSONArray releases, String title) {
    String bestId = "";
    int bestRank = -1;
    if (releases != null) {
      for (int i = 0; i < releases.length(); i++) {
        final JSONObject release = releases.optJSONObject(i);
        if (release != null) {
          final String id = MusicBrainzMetadata.text(release, "id");
          final boolean official = "Official".equalsIgnoreCase(
              MusicBrainzMetadata.text(release, "status"));
          final boolean matchingTitle = title.equalsIgnoreCase(
              MusicBrainzMetadata.text(release, "title"));
          final int rank = (official ? 2 : 0) + (matchingTitle ? 1 : 0);
          if (MusicBrainzMetadata.isMusicBrainzId(id) && rank > bestRank) {
            bestId = id;
            bestRank = rank;
          }
        }
      }
    }
    return bestId;
  }

  @Override
  public List<Song> loadTracks(Album album) throws AlbumDiscoveryException {
    if (SampleSongs.isSampleAlbum(album)) {
      return SampleSongs.albumTracks(album);
    }
    try {
      final JSONObject release = client.lookupRelease(album.getId());
      if (!album.getId().equalsIgnoreCase(MusicBrainzMetadata.text(release, "id"))) {
        throw new JSONException("Release response does not match the selected edition.");
      }
      return readTracks(release.getJSONArray("media"), album);
    } catch (IOException exception) {
      final List<Song> local = SampleSongs.albumTracks(album);
      if (!local.isEmpty() && !Thread.currentThread().isInterrupted()) {
        return local;
      }
      throw new AlbumDiscoveryException(exception);
    } catch (JSONException exception) {
      throw new AlbumDiscoveryException(exception);
    }
  }

  private String quote(String query) {
    return "\"" + query.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
  }

  private List<Album> readAlbums(JSONArray releases) {
    final List<Album> albums = new ArrayList<>();
    final Set<String> seen = new HashSet<>();
    for (int i = 0; i < releases.length(); i++) {
      final JSONObject release = releases.optJSONObject(i);
      if (release != null) {
        final String id = MusicBrainzMetadata.text(release, "id");
        final String title = MusicBrainzMetadata.text(release, "title");
        if (MusicBrainzMetadata.isMusicBrainzId(id) && !title.isEmpty()
            && seen.add(id.toLowerCase(Locale.ROOT))) {
          albums.add(new Album(id, title,
              MusicBrainzMetadata.artistName(release.optJSONArray("artist-credit")),
              MusicBrainzMetadata.text(release, "date"),
              MusicBrainzMetadata.text(release, "country"),
              MusicBrainzMetadata.artworkForRelease(id)));
        }
      }
    }
    if (!releases.isEmpty() && albums.isEmpty()) {
      throw new JSONException("No valid release metadata in the response.");
    }
    return albums;
  }

  private List<Song> readTracks(JSONArray media, Album album) {
    final List<Song> songs = new ArrayList<>();
    int trackCount = 0;
    for (int i = 0; i < media.length(); i++) {
      final JSONObject medium = media.getJSONObject(i);
      final JSONArray tracks = medium.getJSONArray("tracks");
      trackCount += tracks.length();
      for (int j = 0; j < tracks.length(); j++) {
        final JSONObject track = tracks.optJSONObject(j);
        if (track != null) {
          final Song song = toSong(track, album);
          if (song != null) {
            songs.add(song);
          }
        }
      }
    }
    if (trackCount > 0 && songs.isEmpty()) {
      throw new JSONException("No valid track metadata in the response.");
    }
    return songs;
  }

  private Song toSong(JSONObject track, Album album) {
    final JSONObject recording = track.optJSONObject("recording");
    if (recording == null) {
      return null;
    }
    final String id = MusicBrainzMetadata.text(recording, "id");
    String title = MusicBrainzMetadata.text(track, "title");
    if (title.isEmpty()) {
      title = MusicBrainzMetadata.text(recording, "title");
    }
    if (!MusicBrainzMetadata.isMusicBrainzId(id) || title.isEmpty()) {
      return null;
    }
    String artist = MusicBrainzMetadata.artistName(track.optJSONArray("artist-credit"));
    if ("Unknown artist".equals(artist)) {
      artist = MusicBrainzMetadata.artistName(recording.optJSONArray("artist-credit"));
    }
    final int duration = MusicBrainzMetadata.durationSeconds(track);
    return new Song("musicbrainz:" + id, title, artist, album.getTitle(),
        duration > 0 ? duration : MusicBrainzMetadata.durationSeconds(recording),
        album.getArtwork(), MusicBrainzMetadata.releaseYear(album.getReleaseDate()));
  }
}
