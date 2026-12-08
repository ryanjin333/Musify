package data_access;

import java.io.IOException;
import org.json.JSONArray;
import org.json.JSONObject;

/** Manually checks that a real MusicBrainz request succeeds. */
public final class MusicBrainzProbe {
  private MusicBrainzProbe() {
  }

  /**
   * Runs a live search and prints the returned recording metadata.
   *
   * @param args unused command-line arguments
   * @throws IOException if the request fails
   */
  public static void main(String[] args) throws IOException {
    final MusicBrainzClient client = new MusicBrainzClient();
    final String query = "recording:\"Pink + White\" AND artist:\"Frank Ocean\"";
    final JSONObject response = client.searchRecordings(query);
    final JSONArray recordings = response.getJSONArray("recordings");
    System.out.println("MusicBrainz query: " + query);
    System.out.println("Recordings returned: " + recordings.length());
    if (!recordings.isEmpty()) {
      System.out.println("First recording:");
      System.out.println(recordings.getJSONObject(0).toString(2));
    }
  }
}
