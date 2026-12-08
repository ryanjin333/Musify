package data_access;

import entity.Song;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import use_case.search.SearchDataAccessInterface;
import use_case.search.SearchException;
import use_case.search.SearchMode;

/** Adapts MusicBrainz recording search results to Musify songs. */
public final class MusicBrainzSearchDataAccessObject implements SearchDataAccessInterface {
  private final MusicBrainzClient client;

  /**
   * Creates a data source using the shared MusicBrainz client.
   *
   * @param client the client used to retrieve metadata
   */
  public MusicBrainzSearchDataAccessObject(MusicBrainzClient client) {
    this.client = client;
  }

  @Override
  public List<Song> searchSongs(String query, SearchMode mode) throws SearchException {
    final String phrase = "\"" + query.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    final String expression = searchExpression(phrase, mode);
    try {
      final JSONObject response = client.searchRecordings(expression);
      return readSongs(response.getJSONArray("recordings"));
    } catch (IOException | JSONException exception) {
      throw new SearchException(exception);
    }
  }

  private String searchExpression(String phrase, SearchMode mode) {
    switch (mode) {
      case TITLE:
        return "recording:" + phrase;
      case ARTIST:
        return "artist:" + phrase;
      default:
        return "recording:" + phrase + " OR artist:" + phrase;
    }
  }

  private List<Song> readSongs(JSONArray recordings) throws SearchException {
    final List<Song> songs = new ArrayList<>();
    final Set<String> seen = new HashSet<>();
    for (int i = 0; i < recordings.length(); i++) {
      final JSONObject recording = recordings.optJSONObject(i);
      if (recording != null) {
        final String id = MusicBrainzMetadata.text(recording, "id");
        final String title = MusicBrainzMetadata.text(recording, "title");
        if (MusicBrainzMetadata.isMusicBrainzId(id) && !title.isEmpty() && seen.add(id)) {
          songs.add(toSong(recording, id, title));
        }
      }
    }
    if (!recordings.isEmpty() && songs.isEmpty()) {
      throw new SearchException(new JSONException("No valid recording metadata in the response."));
    }
    return songs;
  }

  private Song toSong(JSONObject recording, String id, String title) {
    String album = "Unknown album";
    URI artwork = null;
    final JSONArray releases = recording.optJSONArray("releases");
    if (releases != null) {
      for (int i = 0; i < releases.length(); i++) {
        final JSONObject release = releases.optJSONObject(i);
        if (release != null && !MusicBrainzMetadata.text(release, "title").isEmpty()) {
          album = MusicBrainzMetadata.text(release, "title");
          artwork = MusicBrainzMetadata.artworkForRelease(MusicBrainzMetadata.text(release, "id"));
          break;
        }
      }
    }
    return new Song("musicbrainz:" + id, title,
        MusicBrainzMetadata.artistName(recording.optJSONArray("artist-credit")), album,
        MusicBrainzMetadata.durationSeconds(recording), artwork);
  }
}
