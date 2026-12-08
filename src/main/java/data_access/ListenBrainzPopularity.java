package data_access;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class ListenBrainzPopularity {
  enum Chart {
    ALBUMS("release-groups", "release_groups", "release_group_mbid"),
    SONGS("recordings", "recordings", "recording_mbid");

    private final String path;
    private final String resultsKey;
    private final String idKey;

    Chart(String path, String resultsKey, String idKey) {
      this.path = path;
      this.resultsKey = resultsKey;
      this.idKey = idKey;
    }
  }

  private static final String CHART_ROOT = "https://api.listenbrainz.org/1/stats/sitewide/";
  private final Chart chart;
  private final OkHttpClient client = new OkHttpClient.Builder()
      .callTimeout(3, TimeUnit.SECONDS)
      .retryOnConnectionFailure(false)
      .build();
  private Map<String, Long> listens = Collections.emptyMap();
  private JSONArray chartRows = new JSONArray();
  private Instant refreshAfter = Instant.EPOCH;

  ListenBrainzPopularity(Chart chart) {
    this.chart = chart;
  }

  synchronized Map<String, Long> quarterlyListens() {
    refresh();
    return listens;
  }

  synchronized JSONArray quarterlyRows() {
    refresh();
    return chartRows;
  }

  private void refresh() {
    if (Instant.now().isBefore(refreshAfter)) {
      return;
    }
    final Request request = new Request.Builder()
        .url(CHART_ROOT + chart.path + "?range=quarter&count=1000")
        .header("User-Agent", "Musify/1.0 (https://github.com/ryanjin333/Musify)")
        .build();
    try (Response response = client.newCall(request).execute()) {
      final ResponseBody body = response.body();
      if (!response.isSuccessful() || body == null) {
        throw new IOException("ListenBrainz chart unavailable.");
      }
      final JSONArray results = new JSONObject(body.string()).getJSONObject("payload")
          .getJSONArray(chart.resultsKey);
      final Map<String, Long> counts = new HashMap<>();
      for (int i = 0; i < results.length(); i++) {
        final JSONObject row = results.optJSONObject(i);
        if (row != null) {
          final String id = row.optString(chart.idKey);
          if (MusicBrainzMetadata.isMusicBrainzId(id)) {
            counts.merge(id, row.optLong("listen_count"), Math::max);
          }
        }
      }
      listens = Collections.unmodifiableMap(counts);
      chartRows = results;
      refreshAfter = Instant.now().plus(Duration.ofHours(1));
    } catch (IOException | JSONException exception) {
      refreshAfter = Instant.now().plus(Duration.ofMinutes(5));
    }
  }
}
