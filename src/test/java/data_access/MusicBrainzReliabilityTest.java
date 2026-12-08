package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.junit.jupiter.api.Test;

/** Exercises retry and cooldown policy without a live server or real delays. */
class MusicBrainzReliabilityTest {
  private final AtomicLong clock = new AtomicLong();
  private final List<Long> sleeps = new ArrayList<>();
  private final AtomicInteger calls = new AtomicInteger();

  @Test
  void recoversFromServiceUnavailableWithBackoff() throws IOException {
    final MusicBrainzClient client = client(chain -> calls.incrementAndGet() == 1
        ? response(chain, 503, null, "Unavailable") : response(chain, 200, null, "{}"));
    client.searchRecordings("Song");
    assertEquals(2, calls.get());
    assertEquals(1, sleeps.size());
    assertEquals(TimeUnit.SECONDS.toNanos(2), sleeps.get(0).longValue());
  }

  @Test
  void respectsRetryAfterSecondsAndNormalPacingAcrossEndpoints() throws IOException {
    final MusicBrainzClient client = client(chain -> calls.incrementAndGet() == 1
        ? response(chain, 429, "4", "Slow down") : response(chain, 200, null, "{}"));
    client.searchReleases("Album");
    client.searchRecordings("Song");
    assertEquals(3, calls.get());
    assertEquals(2, sleeps.size());
    assertEquals(TimeUnit.SECONDS.toNanos(4), sleeps.get(0).longValue());
    assertEquals(TimeUnit.SECONDS.toNanos(1), sleeps.get(1).longValue());
  }

  @Test
  void refusesLongCooldownUntilEnoughTimeHasPassed() throws IOException {
    final MusicBrainzClient client = client(chain -> calls.incrementAndGet() == 1
        ? response(chain, 503, "30", "Unavailable") : response(chain, 200, null, "{}"));
    assertThrows(IOException.class, () -> client.searchRecordings("Song"));
    assertThrows(IOException.class, () -> client.searchReleases("Album"));
    assertEquals(1, calls.get());
    assertTrue(sleeps.isEmpty());
    clock.addAndGet(TimeUnit.SECONDS.toNanos(30));
    client.searchReleases("Album");
    assertEquals(2, calls.get());
  }

  @Test
  void recognizesHttpDateRetryAfter() {
    final String date = ZonedDateTime.now(java.time.ZoneOffset.UTC).plusMinutes(2)
        .format(DateTimeFormatter.RFC_1123_DATE_TIME);
    final MusicBrainzClient client = client(chain -> {
      calls.incrementAndGet();
      return response(chain, 503, date, "Unavailable");
    });
    assertThrows(IOException.class, () -> client.searchRecordings("Song"));
    assertThrows(IOException.class, () -> client.searchReleases("Album"));
    assertEquals(1, calls.get());
    assertTrue(sleeps.isEmpty());
  }

  @Test
  void limitsRepeatedServiceFailuresToOneRetry() {
    final MusicBrainzClient client = client(chain -> {
      calls.incrementAndGet();
      return response(chain, 503, "invalid", "Unavailable");
    });
    final IOException failure = assertThrows(IOException.class,
        () -> client.searchRecordings("Song"));
    assertTrue(failure.getMessage().contains("503"));
    assertEquals(2, calls.get());
    assertEquals(1, sleeps.size());
  }

  @Test
  void skipsRequestsDuringCooldownAfterTwoServiceFailures() throws IOException {
    final MusicBrainzClient client = client(chain -> calls.incrementAndGet() <= 2
        ? response(chain, 503, "1", "Unavailable") : response(chain, 200, null, "{}"));

    assertThrows(IOException.class, () -> client.searchRecordings("Song"));
    assertThrows(IOException.class, () -> client.searchReleases("Album"));
    assertEquals(2, calls.get());
    clock.addAndGet(TimeUnit.SECONDS.toNanos(10));
    client.searchReleases("Album");
    assertEquals(3, calls.get());
  }

  @Test
  void reusesRecentSuccessfulSearchesDuringCooldown() throws IOException {
    final MusicBrainzClient client = client(chain -> calls.incrementAndGet() == 1
        ? response(chain, 200, null, "{\"recordings\":[]}")
        : response(chain, 503, "30", "Unavailable"));

    client.searchRecordings("Song");
    assertThrows(IOException.class, () -> client.searchRecordings("Another song"));
    assertTrue(client.searchRecordings("Song").has("recordings"));
    assertEquals(2, calls.get());

    clock.addAndGet(TimeUnit.MINUTES.toNanos(5));
    assertThrows(IOException.class, () -> client.searchRecordings("Song"));
    assertEquals(3, calls.get());
  }

  @Test
  void doesNotCacheAResponseWithoutSearchResults() throws IOException {
    final MusicBrainzClient client = client(chain -> calls.incrementAndGet() == 1
        ? response(chain, 200, null, "{}")
        : response(chain, 200, null, "{\"recordings\":[]}"));

    client.searchRecordings("Song");
    assertTrue(client.searchRecordings("Song").has("recordings"));
    assertEquals(2, calls.get());
  }

  @Test
  void doesNotRetryPermanentHttpFailure() {
    final MusicBrainzClient client = client(chain -> {
      calls.incrementAndGet();
      return response(chain, 400, null, "Bad request");
    });
    assertThrows(IOException.class, () -> client.searchRecordings("Song"));
    assertEquals(1, calls.get());
    assertTrue(sleeps.isEmpty());
  }

  @Test
  void doesNotRetryMalformedJson() {
    final MusicBrainzClient client = client(chain -> {
      calls.incrementAndGet();
      return response(chain, 200, null, "not JSON");
    });
    assertThrows(IOException.class, () -> client.searchRecordings("Song"));
    assertEquals(1, calls.get());
    assertTrue(sleeps.isEmpty());
  }

  @Test
  void retriesOkHttpCallTimeoutOnce() throws IOException {
    final MusicBrainzClient client = client(chain -> {
      if (calls.incrementAndGet() == 1) {
        throw new InterruptedIOException("timeout");
      }
      return response(chain, 200, null, "{}");
    });
    client.searchRecordings("Song");
    assertEquals(2, calls.get());
    assertEquals(TimeUnit.SECONDS.toNanos(2), sleeps.get(0).longValue());
  }

  @Test
  void recoversFromSocketTimeout() throws IOException {
    final MusicBrainzClient client = client(chain -> {
      if (calls.incrementAndGet() == 1) {
        throw new SocketTimeoutException("Test timeout");
      }
      return response(chain, 200, null, "{}");
    });
    client.searchRecordings("Song");
    assertEquals(2, calls.get());
    assertEquals(1, sleeps.size());
  }

  @Test
  void interruptedBackoffPreservesInterruptAndPreventsRetry() {
    final OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
      calls.incrementAndGet();
      return response(chain, 503, null, "Unavailable");
    }).build();
    final MusicBrainzClient client = new MusicBrainzClient(http, clock::get, nanos -> {
      throw new InterruptedException("Test interruption");
    });
    try {
      assertThrows(IOException.class, () -> client.searchRecordings("Song"));
      assertTrue(Thread.currentThread().isInterrupted());
      assertEquals(1, calls.get());
    } finally {
      Thread.interrupted();
    }
  }

  private MusicBrainzClient client(Interceptor interceptor) {
    final OkHttpClient http = new OkHttpClient.Builder().addInterceptor(interceptor).build();
    return new MusicBrainzClient(http, clock::get, nanos -> {
      sleeps.add(nanos);
      clock.addAndGet(nanos);
    });
  }

  private static Response response(Interceptor.Chain chain, int status, String retryAfter,
      String body) {
    final Response.Builder builder = new Response.Builder().request(chain.request())
        .protocol(Protocol.HTTP_1_1).code(status).message("Test response")
        .body(ResponseBody.create(body, MediaType.get("application/json")));
    if (retryAfter != null) {
      builder.header("Retry-After", retryAfter);
    }
    return builder.build();
  }
}
