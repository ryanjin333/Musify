package data_access.spotify;

import data_access.SampleSongs;
import entity.Album;
import entity.Song;
import java.io.IOException;
import java.net.URI;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import okhttp3.OkHttpClient;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import use_case.album.AlbumDiscoveryException;
import use_case.album.AlbumSearchDataAccessInterface;
import use_case.album.AlbumTracksDataAccessInterface;
import use_case.search.SearchDataAccessInterface;
import use_case.search.SearchException;
import use_case.search.SearchMode;
import use_case.suggestion.SuggestedSongsDataAccessInterface;

/** Converts Spotify catalog results to Musify's existing song and album entities. */
public final class SpotifyCatalog implements SearchDataAccessInterface,
    AlbumSearchDataAccessInterface, AlbumTracksDataAccessInterface, SuggestedSongsDataAccessInterface {
  private static final String SONG_PREFIX = "spotify:track:";
  private static final String ALBUM_PREFIX = "spotify:album:";
  private static final int SEARCH_LIMIT = 10;
  private static final int ALBUM_PAGE_SIZE = 50;
  private final SpotifyApi api;

  public SpotifyCatalog(SpotifySession session, OkHttpClient http) {
    api = new SpotifyApi(session, http);
  }

  @Override
  public List<Song> searchSongs(String query, SearchMode mode) throws SearchException {
    final String expression = mode == SearchMode.ALL ? query
        : field(mode == SearchMode.ARTIST ? "artist" : "track", query);
    try {
      return readTracks(search(expression, "track").getJSONObject("tracks").getJSONArray("items"),
          null);
    } catch (IOException | JSONException exception) {
      throw new SearchException(exception);
    }
  }

  @Override
  public List<Album> searchAlbums(String title, String artist) throws AlbumDiscoveryException {
    final String query = artist.isBlank() ? title
        : field("album", title) + " " + field("artist", artist);
    try {
      final JSONArray items = search(query, "album").getJSONObject("albums").getJSONArray("items");
      final List<Album> albums = new ArrayList<>();
      for (Object item : items) {
        if (item instanceof JSONObject) {
          final JSONObject object = (JSONObject) item;
          final String id = object.optString("id");
          final String name = object.optString("name");
          if (validId(id) && !name.isBlank()) {
            albums.add(new Album(ALBUM_PREFIX + id, name, artists(object),
                object.optString("release_date"), "", artwork(object)));
          }
        }
      }
      return albums;
    } catch (IOException | JSONException exception) {
      throw new AlbumDiscoveryException(exception);
    }
  }

  @Override
  public List<Song> loadTracks(Album album) throws AlbumDiscoveryException {
    final String id = album.getId().startsWith(ALBUM_PREFIX)
        ? album.getId().substring(ALBUM_PREFIX.length()) : "";
    if (!validId(id)) {
      throw new AlbumDiscoveryException(new IOException("Invalid Spotify album identifier."));
    }
    try {
      final List<Song> songs = new ArrayList<>();
      int offset = 0;
      boolean hasNext;
      do {
        final JSONObject page = api.get(SpotifyApi.endpoint("albums/" + id + "/tracks")
            .addQueryParameter("limit", Integer.toString(ALBUM_PAGE_SIZE))
            .addQueryParameter("offset", Integer.toString(offset)));
        final JSONArray items = page.getJSONArray("items");
        songs.addAll(readTracks(items, album));
        offset += items.length();
        hasNext = !page.isNull("next") && !items.isEmpty() && offset < page.optInt("total", offset);
      } while (hasNext);
      return songs;
    } catch (IOException | JSONException exception) {
      throw new AlbumDiscoveryException(exception);
    }
  }

  @Override
  public List<Song> popularSongs() {
    try {
      return readTracks(api.get(SpotifyApi.endpoint("me/top/tracks")
          .addQueryParameter("time_range", "short_term").addQueryParameter("limit", "20"))
          .getJSONArray("items"), null);
    } catch (IOException | JSONException exception) {
      return List.of();
    }
  }

  @Override
  public List<Song> relatedSongs(List<Song> playlistTracks) {
    final Set<String> artists = new LinkedHashSet<>();
    for (Song song : playlistTracks) {
      if (!song.getArtist().isBlank() && !"Unknown artist".equals(song.getArtist())) {
        artists.add(song.getArtist().split(", ", 2)[0]);
      }
      if (artists.size() == 2) {
        break;
      }
    }
    final List<Song> related = new ArrayList<>();
    for (String artist : artists) {
      try {
        related.addAll(searchSongs(artist, SearchMode.ARTIST));
      } catch (SearchException exception) {
        break;
      }
    }
    return related;
  }

  /** Resolves older saved tracks without changing the user's playlist data. */
  public String playbackUri(Song song) throws IOException {
    if (song.getId().startsWith(SONG_PREFIX)
        && validId(song.getId().substring(SONG_PREFIX.length()))) {
      return song.getId();
    }
    final String seeded = SampleSongs.spotifyUriForLegacyDemo(song.getId());
    if (!seeded.isEmpty()) {
      return seeded;
    }
    final String leadArtist = song.getArtist().split("(?i), | feat\\.? | ft\\.? | featuring ", 2)[0];
    final String query = field("track", song.getTitle()) + " " + field("artist", leadArtist);
    try {
      final List<Song> matches = readTracks(search(query, "track").getJSONObject("tracks")
          .getJSONArray("items"), null).stream().filter(candidate ->
              normalize(song.getTitle()).equals(normalize(candidate.getTitle()))
                  && normalizedCredit(song.getArtist()).equals(normalizedCredit(candidate.getArtist())))
          .collect(Collectors.toList());
      return matches.stream().filter(candidate ->
          normalize(song.getAlbum()).equals(normalize(candidate.getAlbum())))
          .findFirst().or(() -> matches.stream().findFirst()).map(Song::getId)
          .orElseThrow(() -> new IOException("No matching recording found on Spotify."));
    } catch (JSONException exception) {
      throw new IOException("Spotify returned invalid track information.", exception);
    }
  }

  private JSONObject search(String query, String type) throws IOException {
    return api.get(SpotifyApi.endpoint("search").addQueryParameter("q", query)
        .addQueryParameter("type", type).addQueryParameter("limit", Integer.toString(SEARCH_LIMIT)));
  }

  private static List<Song> readTracks(JSONArray items, Album selectedAlbum) {
    final List<Song> songs = new ArrayList<>();
    for (Object item : items) {
      if (item instanceof JSONObject) {
        final JSONObject track = (JSONObject) item;
        final String id = track.optString("id");
        final String title = track.optString("name");
        if (validId(id) && !title.isBlank() && !track.optBoolean("is_local")) {
          final JSONObject metadata = track.optJSONObject("album");
          final String album = selectedAlbum == null
              ? metadata == null ? "Unknown album" : metadata.optString("name", "Unknown album")
              : selectedAlbum.getTitle();
          final URI image = selectedAlbum == null ? artwork(metadata) : selectedAlbum.getArtwork();
          final String date = selectedAlbum == null
              ? metadata == null ? "" : metadata.optString("release_date")
              : selectedAlbum.getReleaseDate();
          final String year = date.length() >= 4 ? date.substring(0, 4) : "";
          songs.add(new Song(SONG_PREFIX + id, title, artists(track), album,
              Math.max(0, track.optInt("duration_ms")) / 1000, image, year));
        }
      }
    }
    return songs;
  }

  private static URI artwork(JSONObject album) {
    final JSONArray images = album == null ? null : album.optJSONArray("images");
    if (images != null && !images.isEmpty()) {
      final JSONObject image = images.optJSONObject(Math.min(1, images.length() - 1));
      if (image != null) {
        try {
          final URI uri = URI.create(image.optString("url"));
          if ("https".equals(uri.getScheme()) && uri.getHost() != null) {
            return uri;
          }
        } catch (IllegalArgumentException ignored) {
          return null;
        }
      }
    }
    return null;
  }

  private static String artists(JSONObject item) {
    final JSONArray data = item.optJSONArray("artists");
    final List<String> names = new ArrayList<>();
    if (data != null) {
      for (int index = 0; index < data.length(); index++) {
        final JSONObject artist = data.optJSONObject(index);
        if (artist != null && !artist.optString("name").isBlank()) {
          names.add(artist.getString("name"));
        }
      }
    }
    return names.isEmpty() ? "Unknown artist" : String.join(", ", names);
  }

  private static String field(String name, String text) {
    return name + ":\"" + text.replace("\\", " ").replace("\"", " ") + "\"";
  }

  private static String normalize(String text) {
    return Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
        .replaceAll("\\p{M}+", "").replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
  }

  private static String normalizedCredit(String artist) {
    return normalize(artist).replaceAll("\\b(?:feat|featuring|ft)\\b ", "");
  }

  private static boolean validId(String id) {
    return id.matches("[A-Za-z0-9]{22}");
  }
}
