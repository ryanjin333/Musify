package data_access;

import entity.Song;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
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
  private final YouTubeVideoVerifier videoVerifier;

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
    this(client, recentListens, new YouTubeVideoVerifier());
  }

  MusicBrainzSearchDataAccessObject(MusicBrainzClient client,
      Supplier<Map<String, Long>> recentListens, YouTubeVideoVerifier videoVerifier) {
    this.client = client;
    this.recentListens = recentListens;
    this.videoVerifier = videoVerifier;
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

  /** Searches MusicBrainz and retains recordings with an available linked YouTube video. */
  public List<Song> searchYouTubeSongs(String query, SearchMode mode) throws SearchException {
    final String expression = searchExpression(query, mode);
    final List<Song> matches = new ArrayList<>();
    final Set<String> checked = new HashSet<>();
    try {
      try {
        collectLinkedSongs("(" + expression + ") AND video:true", checked, matches);
      } catch (IOException exception) {
        if (Thread.currentThread().isInterrupted()) {
          throw exception;
        }
        // A normal recording search can still succeed when the video filter is unavailable.
      }
      if (matches.isEmpty()) {
        collectLinkedSongs(expression, checked, matches);
      }
    } catch (IOException | JSONException exception) {
      throw new SearchException(exception);
    }
    return matches;
  }

  private void collectLinkedSongs(String expression, Set<String> checked, List<Song> matches)
      throws IOException, SearchException {
    final List<Song> candidates = readSongs(client.searchRecordings(expression)
        .getJSONArray("recordings"));
    int lookups = 0;
    IOException lookupFailure = null;
    for (Song song : candidates) {
      if (checked.contains(song.getId())) {
        continue;
      }
      final String id = song.getId().substring(SONG_ID_PREFIX.length());
      try {
        if (!verifiedLinks(id).isEmpty()) {
          matches.add(song);
        }
        checked.add(song.getId());
      } catch (IOException exception) {
        lookupFailure = exception;
        break;
      }
      if (++lookups == 4) {
        break;
      }
    }
    if (matches.isEmpty() && lookupFailure != null) {
      throw lookupFailure;
    }
  }

  /** Finds video links for a saved song, including older entries without a recording ID. */
  public List<String> lookupSongVideoLinks(Song song) throws IOException {
    final Set<String> checked = new HashSet<>();
    if (song.getId().startsWith(SONG_ID_PREFIX)) {
      final String id = song.getId().substring(SONG_ID_PREFIX.length());
      checked.add(id);
      final List<String> links = verifiedLinks(id);
      if (!links.isEmpty()) {
        return links;
      }
    }

    final String query = "recording:" + quote(song.getTitle()) + " AND artist:"
        + quote(song.getArtist());
    try {
      final List<String> links = findMatchingSongLinks(song, query + " AND video:true", checked);
      if (!links.isEmpty()) {
        return links;
      }
    } catch (IOException exception) {
      if (Thread.currentThread().isInterrupted()) {
        throw exception;
      }
    }
    return findMatchingSongLinks(song, query, checked);
  }

  private List<String> findMatchingSongLinks(Song song, String expression, Set<String> checked)
      throws IOException {
    final JSONArray recordings = client.searchRecordings(expression).getJSONArray("recordings");
    int lookups = 0;
    for (int index = 0; index < recordings.length() && lookups < 4; index++) {
      final JSONObject recording = recordings.optJSONObject(index);
      if (recording == null) {
        continue;
      }
      final String id = MusicBrainzMetadata.text(recording, "id");
      final String artist = MusicBrainzMetadata.artistName(recording.optJSONArray("artist-credit"));
      if (MusicBrainzMetadata.isMusicBrainzId(id)
          && song.getTitle().equalsIgnoreCase(MusicBrainzMetadata.text(recording, "title"))
          && song.getArtist().equalsIgnoreCase(artist) && !checked.contains(id)) {
        lookups++;
        final List<String> links = verifiedLinks(id);
        checked.add(id);
        if (!links.isEmpty()) {
          return links;
        }
      }
    }
    return Collections.emptyList();
  }

  private List<String> verifiedLinks(String recordingId) throws IOException {
    return videoVerifier.availableLinks(client.lookupRecordingLinks(recordingId));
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
