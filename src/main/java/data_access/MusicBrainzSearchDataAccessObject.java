package data_access;

import entity.Song;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import use_case.search.SearchDataAccessInterface;
import use_case.search.SearchException;
import use_case.search.SearchMode;

/** Adapts MusicBrainz recording search results to Musify songs. */
public final class MusicBrainzSearchDataAccessObject implements SearchDataAccessInterface {
  private static final String SONG_ID_PREFIX = "musicbrainz:";
  private final MusicBrainzClient client;
  private final Supplier<Map<String, Long>> recentListens;

  /**
   * Creates a data source using the shared MusicBrainz client.
   *
   * @param client the client used to retrieve metadata
   */
  public MusicBrainzSearchDataAccessObject(MusicBrainzClient client) {
    this(client, new ListenBrainzPopularity(ListenBrainzPopularity.Chart.SONGS)::quarterlyListens);
  }

  public MusicBrainzSearchDataAccessObject(MusicBrainzClient client, ListenBrainzSongCatalog chart) {
    this(client, chart::quarterlyListens);
  }

  MusicBrainzSearchDataAccessObject(MusicBrainzClient client,
      Supplier<Map<String, Long>> recentListens) {
    this.client = client;
    this.recentListens = recentListens;
  }

  @Override
  public List<Song> searchSongs(String query, SearchMode mode) throws SearchException {
    final String expression = searchExpression(query, mode);
    try {
      final JSONObject response = client.searchRecordings(expression);
      final List<Song> songs = readSongs(response.getJSONArray("recordings"));
      if (songs.size() > 1) {
        final Map<String, Long> listens = recentListens.get();
        songs.sort(Comparator.comparingLong((Song song) ->
            listens.getOrDefault(song.getId().substring(SONG_ID_PREFIX.length()), 0L)).reversed());
      }
      return songs;
    } catch (IOException | JSONException exception) {
      throw new SearchException(exception);
    }
  }

  private String searchExpression(String query, SearchMode mode) {
    final String phrase = quote(query);
    switch (mode) {
      case TITLE:
        return "recording:" + phrase;
      case ARTIST:
        return "artist:" + phrase;
      default:
        final String phraseMatch = titleOrArtist(phrase);
        final List<String> terms = new ArrayList<>();
        for (String word : query.split("\\s+")) {
          if (word.codePoints().anyMatch(Character::isLetterOrDigit)) {
            terms.add("(" + titleOrArtist(quote(word)) + ")");
          }
        }
        return terms.size() < 2
            ? phraseMatch : phraseMatch + " OR (" + String.join(" AND ", terms) + ")";
    }
  }

  private String titleOrArtist(String phrase) {
    return "recording:" + phrase + " OR artist:" + phrase;
  }

  private String quote(String text) {
    return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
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
    return new Song(SONG_ID_PREFIX + id, title,
        MusicBrainzMetadata.artistName(recording.optJSONArray("artist-credit")), album,
        MusicBrainzMetadata.durationSeconds(recording), artwork,
        MusicBrainzMetadata.releaseYear(MusicBrainzMetadata.text(recording, "first-release-date")));
  }
}
