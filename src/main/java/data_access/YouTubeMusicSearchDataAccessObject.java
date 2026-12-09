package data_access;

import entity.Song;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import use_case.search.SearchDataAccessInterface;
import use_case.search.SearchException;
import use_case.search.SearchMode;
import util.YouTubeLink;

/** Reads song results from the public YouTube Music web client. */
public final class YouTubeMusicSearchDataAccessObject implements SearchDataAccessInterface {
  private static final String ORIGIN = "https://music.youtube.com";
  private static final String SONG_FILTER = "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D";
  private static final String ID_PREFIX = "youtube:";
  private static final MediaType JSON = MediaType.get("application/json");
  private static final String SEARCH_SECTIONS = "/contents/tabbedSearchResultsRenderer/tabs/0"
      + "/tabRenderer/content/sectionListRenderer/contents";
  private final OkHttpClient client;

  public YouTubeMusicSearchDataAccessObject() {
    this(new OkHttpClient.Builder().callTimeout(4, TimeUnit.SECONDS).build());
  }

  YouTubeMusicSearchDataAccessObject(OkHttpClient client) {
    this.client = client;
  }

  @Override
  public List<Song> searchSongs(String query, SearchMode mode) throws SearchException {
    final JSONObject webClient = new JSONObject().put("clientName", "WEB_REMIX")
        .put("clientVersion", "1.20261201.01.00").put("hl", "en");
    final JSONObject payload = new JSONObject()
        .put("context", new JSONObject().put("client", webClient))
        .put("query", query).put("params", SONG_FILTER);
    final Request request = new Request.Builder()
        .url(ORIGIN + "/youtubei/v1/search?prettyPrint=false")
        .header("Origin", ORIGIN).post(RequestBody.create(payload.toString(), JSON)).build();
    try (Response response = client.newCall(request).execute()) {
      final ResponseBody body = response.body();
      if (!response.isSuccessful() || body == null) {
        throw new IOException("YouTube Music returned HTTP " + response.code() + ".");
      }
      return readSongs(new JSONObject(body.string()));
    } catch (IOException | JSONException exception) {
      throw new SearchException(exception);
    }
  }

  /** Returns the saved video ID for songs discovered through YouTube Music. */
  public static String savedVideoId(Song song) {
    final String id = song.getId();
    return id.startsWith(ID_PREFIX) ? YouTubeLink.videoId(id.substring(ID_PREFIX.length())) : null;
  }

  private static List<Song> readSongs(JSONObject response) {
    final Object content = response.query(SEARCH_SECTIONS);
    if (!(content instanceof JSONArray)) {
      throw new JSONException("Missing YouTube Music search sections.");
    }
    final Map<String, Song> songs = new LinkedHashMap<>();
    for (Object section : (JSONArray) content) {
      if (section instanceof JSONObject) {
        final JSONArray rows = arrayAt((JSONObject) section, "/musicShelfRenderer/contents");
        for (Object item : rows) {
          if (item instanceof JSONObject) {
            final JSONObject row = ((JSONObject) item).optJSONObject("musicResponsiveListItemRenderer");
            final Song song = row == null ? null : readSong(row);
            if (song != null) {
              songs.putIfAbsent(song.getId(), song);
            }
          }
        }
      }
    }
    return new ArrayList<>(songs.values());
  }

  private static Song readSong(JSONObject row) {
    final String id = YouTubeLink.videoId(textAt(row, "/playlistItemData/videoId"));
    final String title = textAt(row,
        "/flexColumns/0/musicResponsiveListItemFlexColumnRenderer/text/runs/0/text");
    if (id == null || title.isBlank()) {
      return null;
    }
    final JSONArray details = arrayAt(row,
        "/flexColumns/1/musicResponsiveListItemFlexColumnRenderer/text/runs");
    final List<String> artists = new ArrayList<>();
    String album = "Unknown album";
    int duration = 0;
    for (Object detail : details) {
      if (detail instanceof JSONObject) {
        final JSONObject run = (JSONObject) detail;
        final String text = run.optString("text");
        final String browseId = textAt(run, "/navigationEndpoint/browseEndpoint/browseId");
        if (browseId.startsWith("UC")) {
          artists.add(text);
        } else if (browseId.startsWith("MPRE")) {
          album = text;
        } else if (text.matches("(?:[0-9]{1,2}:)?[0-9]{1,2}:[0-9]{2}")) {
          duration = parseDuration(text);
        }
      }
    }
    final String artist = artists.isEmpty() ? textAt(row,
        "/flexColumns/1/musicResponsiveListItemFlexColumnRenderer/text/runs/0/text")
        : String.join(", ", artists);
    return new Song(ID_PREFIX + id, title, artist.isBlank() ? "Unknown artist" : artist,
        album, duration, artwork(row));
  }

  private static int parseDuration(String text) {
    int seconds = 0;
    for (String part : text.split(":")) {
      seconds = seconds * 60 + Integer.parseInt(part);
    }
    return seconds;
  }

  private static URI artwork(JSONObject row) {
    final JSONArray images = arrayAt(row, "/thumbnail/musicThumbnailRenderer/thumbnail/thumbnails");
    final JSONObject image = images.optJSONObject(images.length() - 1);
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
    return null;
  }

  private static JSONArray arrayAt(JSONObject data, String path) {
    final Object value = data.optQuery(path);
    return value instanceof JSONArray ? (JSONArray) value : new JSONArray();
  }

  private static String textAt(JSONObject data, String path) {
    final Object value = data.optQuery(path);
    return value instanceof String ? (String) value : "";
  }
}
