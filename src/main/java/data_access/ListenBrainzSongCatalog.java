package data_access;

import entity.Song;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import use_case.suggestion.SuggestedSongsDataAccessInterface;

public final class ListenBrainzSongCatalog implements SuggestedSongsDataAccessInterface {
  private static final String RADIO_URL = "https://api.listenbrainz.org/1/lb-radio/artist/";
  private static final String METADATA_URL = "https://api.listenbrainz.org/1/metadata/recording/";
  private static final int MAX_SEEDS = 2;
  private static final int MAX_CACHE_ENTRIES = 32;
  private static final String SONG_ID_PREFIX = "musicbrainz:";
  private final MusicBrainzClient musicBrainz;
  private final ListenBrainzPopularity chart =
      new ListenBrainzPopularity(ListenBrainzPopularity.Chart.SONGS);
  private final OkHttpClient client = new OkHttpClient.Builder()
      .callTimeout(3, TimeUnit.SECONDS).retryOnConnectionFailure(false).build();
  private final Map<String, String> artistIds = new LinkedHashMap<>();
  private final Map<String, Set<String>> similarArtists = new LinkedHashMap<>();

  public ListenBrainzSongCatalog(MusicBrainzClient musicBrainz) {
    this.musicBrainz = musicBrainz;
  }

  Map<String, Long> quarterlyListens() {
    return chart.quarterlyListens();
  }

  @Override
  public List<Song> popularSongs() {
    return songs(chart.quarterlyRows(), Collections.emptySet());
  }

  @Override
  public synchronized List<Song> relatedSongs(List<Song> playlistTracks) {
    final JSONArray rows = chart.quarterlyRows();
    if (rows.isEmpty()) {
      return Collections.emptyList();
    }
    final Map<String, Integer> artistFrequency = new LinkedHashMap<>();
    for (Song track : playlistTracks) {
      artistFrequency.merge(track.getArtist(), 1, Integer::sum);
    }
    final Set<String> related = new HashSet<>();
    artistFrequency.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
        .limit(MAX_SEEDS).map(entry -> artistId(entry.getKey(), rows))
        .filter(id -> !id.isEmpty()).forEach(id -> {
          related.add(id);
          related.addAll(similarTo(id));
        });
    return related.isEmpty() ? Collections.emptyList() : songs(rows, related);
  }

  @Override
  public List<Song> withTrackMetadata(List<Song> songs) {
    if (songs.isEmpty()) {
      return songs;
    }
    final String ids = songs.stream().map(this::recordingId).collect(Collectors.joining(","));
    final HttpUrl url = HttpUrl.get(METADATA_URL).newBuilder()
        .addQueryParameter("recording_mbids", ids).build();
    final Request request = listenBrainzRequest(url);
    try (Response response = client.newCall(request).execute()) {
      final ResponseBody body = response.body();
      if (response.isSuccessful() && body != null) {
        final JSONObject metadata = new JSONObject(body.string());
        return songs.stream().map(song -> withTrackMetadata(song, metadata))
            .collect(Collectors.toList());
      }
    } catch (IOException | JSONException exception) {
      return songs;
    }
    return songs;
  }

  private Song withTrackMetadata(Song song, JSONObject metadata) {
    final JSONObject match = metadata.optJSONObject(recordingId(song));
    final JSONObject recording = match == null ? null : match.optJSONObject("recording");
    if (recording == null) {
      return song;
    }
    return new Song(song.getId(), song.getTitle(), song.getArtist(), song.getAlbum(),
        MusicBrainzMetadata.durationSeconds(recording), song.getArtwork(),
        MusicBrainzMetadata.releaseYear(recording.optString("first_release_date")));
  }

  private String recordingId(Song song) {
    return song.getId().substring(SONG_ID_PREFIX.length());
  }

  private String artistId(String name, JSONArray rows) {
    final String key = normalize(name);
    if (artistIds.containsKey(key)) {
      return artistIds.get(key);
    }
    for (int i = 0; i < rows.length(); i++) {
      final JSONObject row = rows.optJSONObject(i);
      if (row != null && key.equals(normalize(row.optString("artist_name")))) {
        final JSONArray ids = row.optJSONArray("artist_mbids");
        if (ids != null && ids.length() == 1 && MusicBrainzMetadata.isMusicBrainzId(ids.optString(0))) {
          return remember(artistIds, key, ids.optString(0));
        }
      }
    }
    try {
      final JSONArray matches = musicBrainz.searchArtists(name).getJSONArray("artists");
      for (int i = 0; i < matches.length(); i++) {
        final JSONObject artist = matches.optJSONObject(i);
        if (artist != null && key.equals(normalize(artist.optString("name")))
            && MusicBrainzMetadata.isMusicBrainzId(artist.optString("id"))) {
          return remember(artistIds, key, artist.optString("id"));
        }
      }
      return remember(artistIds, key, "");
    } catch (IOException | JSONException exception) {
      return "";
    }
  }

  private Set<String> similarTo(String artistId) {
    if (similarArtists.containsKey(artistId)) {
      return similarArtists.get(artistId);
    }
    final HttpUrl url = HttpUrl.get(RADIO_URL).newBuilder().addPathSegment(artistId)
        .addQueryParameter("mode", "easy").addQueryParameter("max_similar_artists", "20")
        .addQueryParameter("max_recordings_per_artist", "1")
        .addQueryParameter("pop_begin", "0").addQueryParameter("pop_end", "100").build();
    final Request request = listenBrainzRequest(url);
    try (Response response = client.newCall(request).execute()) {
      final ResponseBody body = response.body();
      if (response.isSuccessful() && body != null) {
        final Set<String> ids = new JSONObject(body.string()).keySet().stream()
            .filter(MusicBrainzMetadata::isMusicBrainzId).collect(Collectors.toSet());
        return remember(similarArtists, artistId, ids);
      }
    } catch (IOException | JSONException exception) {
      return Collections.emptySet();
    }
    return Collections.emptySet();
  }

  private Request listenBrainzRequest(HttpUrl url) {
    return new Request.Builder().url(url)
        .header("User-Agent", "Musify/1.0 (https://github.com/ryanjin333/Musify)").build();
  }

  private static <T> T remember(Map<String, T> cache, String key, T value) {
    if (cache.size() >= MAX_CACHE_ENTRIES) {
      cache.remove(cache.keySet().iterator().next());
    }
    cache.put(key, value);
    return value;
  }

  private List<Song> songs(JSONArray rows, Set<String> eligibleArtists) {
    final List<Song> songs = new ArrayList<>();
    for (int i = 0; i < rows.length(); i++) {
      final JSONObject row = rows.optJSONObject(i);
      if (row != null && (eligibleArtists.isEmpty() || matchesArtist(row, eligibleArtists))) {
        final String recordingId = row.optString("recording_mbid");
        final String title = MusicBrainzMetadata.text(row, "track_name");
        final String artist = MusicBrainzMetadata.text(row, "artist_name");
        if (MusicBrainzMetadata.isMusicBrainzId(recordingId) && !title.isEmpty()
            && !artist.isEmpty()) {
          final String releaseId = row.optString("caa_release_mbid", row.optString("release_mbid"));
          songs.add(new Song(SONG_ID_PREFIX + recordingId, title, artist,
              row.optString("release_name"), 0, MusicBrainzMetadata.artworkForRelease(releaseId)));
        }
      }
    }
    return songs;
  }

  private boolean matchesArtist(JSONObject row, Set<String> eligibleArtists) {
    final JSONArray artists = row.optJSONArray("artist_mbids");
    if (artists != null) {
      for (int i = 0; i < artists.length(); i++) {
        if (eligibleArtists.contains(artists.optString(i))) {
          return true;
        }
      }
    }
    return false;
  }

  private String normalize(String text) {
    return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
  }
}
