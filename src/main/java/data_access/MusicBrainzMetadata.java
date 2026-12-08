package data_access;

import java.net.URI;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONObject;

/** Converts common MusicBrainz metadata fields into values used by Musify. */
final class MusicBrainzMetadata {
  private static final int MILLIS_PER_SECOND = 1000;
  private static final String COVER_URL = "https://coverartarchive.org/release/";

  private MusicBrainzMetadata() {
  }

  static String text(JSONObject object, String key) {
    final Object value = object.opt(key);
    return value instanceof String ? ((String) value).trim() : "";
  }

  static boolean isMusicBrainzId(String id) {
    try {
      return UUID.fromString(id).toString().equalsIgnoreCase(id);
    } catch (IllegalArgumentException exception) {
      return false;
    }
  }

  static String artistName(JSONArray credits) {
    final StringBuilder names = new StringBuilder();
    String separator = "";
    if (credits != null) {
      for (int i = 0; i < credits.length(); i++) {
        final JSONObject credit = credits.optJSONObject(i);
        if (credit != null) {
          String name = text(credit, "name");
          final JSONObject artist = credit.optJSONObject("artist");
          if (name.isEmpty() && artist != null) {
            name = text(artist, "name");
          }
          if (!name.isEmpty()) {
            names.append(separator).append(name);
            separator = credit.optString("joinphrase", " / ");
          }
        }
      }
    }
    return names.length() == 0 ? "Unknown artist" : names.toString();
  }

  static int durationSeconds(JSONObject recording) {
    final int millis = recording.optInt("length", 0);
    return Math.max(0, millis) / MILLIS_PER_SECOND;
  }

  static String releaseYear(String releaseDate) {
    final int separator = releaseDate.indexOf('-');
    final String year = separator < 0 ? releaseDate : releaseDate.substring(0, separator);
    return year.matches("[0-9]{4}") ? year : "";
  }

  static URI artworkForRelease(String releaseId) {
    return isMusicBrainzId(releaseId) ? URI.create(COVER_URL + releaseId + "/front-250") : null;
  }
}
