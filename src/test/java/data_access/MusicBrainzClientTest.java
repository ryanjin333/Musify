package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

/** Tests the HTTP client without directly contacting MusicBrainz. */
class MusicBrainzClientTest {
  private static final String JSON = "{\"recordings\":[{\"title\":\"Pink + White\"}]}";

  @Test
  void sendsSearchRequestAndReadsJson() throws IOException {
    final String query = "recording:\"Pink + White\"";
    final OkHttpClient httpClient = new OkHttpClient.Builder()
        .addInterceptor(chain -> {
          assertEquals("musicbrainz.org", chain.request().url().host());
          assertEquals("/ws/2/recording", chain.request().url().encodedPath());
          assertEquals(query, chain.request().url().queryParameter("query"));
          assertEquals("json", chain.request().url().queryParameter("fmt"));
          assertEquals("20", chain.request().url().queryParameter("limit"));
          assertEquals("application/json", chain.request().header("Accept"));
          assertEquals("Musify/1.0 (https://github.com/ryanjin333/Musify)",
              chain.request().header("User-Agent"));
          return new Response.Builder()
              .request(chain.request())
              .protocol(Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .body(ResponseBody.create(JSON, MediaType.get("application/json")))
              .build();
        }).build();

    final JSONObject result = new MusicBrainzClient(httpClient).searchRecordings(query);
    assertEquals("Pink + White", result.getJSONArray("recordings")
        .getJSONObject(0).getString("title"));
  }

  @Test
  void reportsUnsuccessfulHttpStatus() {
    final MusicBrainzClient client = clientReturning(503, "Unavailable");
    final IOException error = assertThrows(IOException.class,
        () -> client.searchRecordings("Frank Ocean"));
    assertTrue(error.getMessage().contains("503"));
  }

  @Test
  void reportsInvalidJson() {
    final MusicBrainzClient client = clientReturning(200, "not JSON");
    final IOException error = assertThrows(IOException.class,
        () -> client.searchRecordings("Frank Ocean"));
    assertEquals("MusicBrainz returned invalid JSON.", error.getMessage());
  }

  @Test
  void reportsConnectionFailure() {
    final OkHttpClient httpClient = new OkHttpClient.Builder()
        .addInterceptor(chain -> {
          throw new IOException("Connection unavailable");
        }).build();
    final MusicBrainzClient client = new MusicBrainzClient(httpClient);
    assertThrows(IOException.class, () -> client.searchRecordings("Frank Ocean"));
  }

  private MusicBrainzClient clientReturning(int status, String body) {
    final OkHttpClient httpClient = new OkHttpClient.Builder()
        .addInterceptor(chain -> new Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message("Test response")
            .body(ResponseBody.create(body, MediaType.get("application/json")))
            .build())
        .build();
    return new MusicBrainzClient(httpClient);
  }
}
