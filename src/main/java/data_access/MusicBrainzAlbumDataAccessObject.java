package data_access;

import entity.Album;
import entity.Song;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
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

  /**
   * Creates an album data source using the shared music metadata client.
   *
   * @param client the MusicBrainz client shared with recording searches
   */
  public MusicBrainzAlbumDataAccessObject(MusicBrainzClient client) {
    this.client = client;
  }

  @Override
  public List<Album> searchAlbums(String query, String artist) throws AlbumDiscoveryException {
    String expression = "release:" + quote(query) + " AND primarytype:album";
    if (artist != null && !artist.trim().isEmpty()) {
      expression += " AND artist:" + quote(artist.trim());
    }
    try {
      final JSONObject response = client.searchReleases(expression);
      return readAlbums(response.getJSONArray("releases"));
    } catch (IOException | JSONException exception) {
      throw new AlbumDiscoveryException(exception);
    }
  }

  @Override
  public List<Song> loadTracks(Album album) throws AlbumDiscoveryException {
    try {
      final JSONObject release = client.lookupRelease(album.getId());
      if (!album.getId().equalsIgnoreCase(MusicBrainzMetadata.text(release, "id"))) {
        throw new JSONException("Release response does not match the selected edition.");
      }
      return readTracks(release.getJSONArray("media"), album);
    } catch (IOException | JSONException exception) {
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
        album.getArtwork());
  }
}
