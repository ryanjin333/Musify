package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Album;
import entity.Song;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import use_case.album.AlbumDiscoveryException;
import use_case.album.AlbumTracksDataAccessInterface;

/** Exercises the proxy independently of MusicBrainz and Swing. */
class CachingAlbumTracksDataAccessObjectTest {
  @Test
  void cachesByEditionIdentifierAndPreservesOrderAndRepeatedTracks()
      throws AlbumDiscoveryException {
    final AtomicInteger calls = new AtomicInteger();
    final Song first = song("first");
    final Song second = song("second");
    final List<Song> source = new ArrayList<>(Arrays.asList(first, second, first));
    final AlbumTracksDataAccessInterface proxy = new CachingAlbumTracksDataAccessObject(album -> {
      calls.incrementAndGet();
      return source;
    });
    final List<Song> loaded = proxy.loadTracks(album("edition-a"));
    source.clear();
    assertEquals(Arrays.asList(first, second, first), loaded);
    assertEquals(loaded, proxy.loadTracks(album("edition-a")));
    assertEquals(1, calls.get());
    assertThrows(UnsupportedOperationException.class, loaded::clear);
  }

  @Test
  void evictsLeastRecentlyUsedEditionRatherThanOldestInsertion()
      throws AlbumDiscoveryException {
    final List<String> requests = new ArrayList<>();
    final AlbumTracksDataAccessInterface proxy = new CachingAlbumTracksDataAccessObject(album -> {
      requests.add(album.getId());
      return Collections.singletonList(song(album.getId()));
    }, 2);
    proxy.loadTracks(album("a"));
    proxy.loadTracks(album("b"));
    proxy.loadTracks(album("a"));
    proxy.loadTracks(album("c"));
    assertEquals("a", proxy.loadTracks(album("a")).get(0).getId());
    assertEquals("b", proxy.loadTracks(album("b")).get(0).getId());
    assertEquals(Arrays.asList("a", "b", "c", "b"), requests);
  }

  @Test
  void retriesAfterFailureAndDoesNotEvictSuccessfulEntry() throws AlbumDiscoveryException {
    final AtomicInteger calls = new AtomicInteger();
    final AlbumTracksDataAccessInterface proxy = new CachingAlbumTracksDataAccessObject(album -> {
      if (calls.incrementAndGet() == 2) {
        throw new AlbumDiscoveryException(new IOException("Temporary failure"));
      }
      return Collections.singletonList(song(album.getId()));
    }, 1);
    proxy.loadTracks(album("a"));
    assertThrows(AlbumDiscoveryException.class, () -> proxy.loadTracks(album("b")));
    proxy.loadTracks(album("a"));
    assertEquals(2, calls.get());
    assertEquals("b", proxy.loadTracks(album("b")).get(0).getId());
    proxy.loadTracks(album("b"));
    assertEquals(3, calls.get());
  }

  @Test
  void cachesSuccessfulEmptyTrackList() throws AlbumDiscoveryException {
    final AtomicInteger calls = new AtomicInteger();
    final AlbumTracksDataAccessInterface proxy = new CachingAlbumTracksDataAccessObject(album -> {
      calls.incrementAndGet();
      return Collections.emptyList();
    });
    assertTrue(proxy.loadTracks(album("a")).isEmpty());
    assertTrue(proxy.loadTracks(album("a")).isEmpty());
    assertEquals(1, calls.get());
  }

  @Test
  void rejectsNonPositiveCapacity() {
    assertThrows(IllegalArgumentException.class,
        () -> new CachingAlbumTracksDataAccessObject(album -> Collections.emptyList(), 0));
  }

  private Album album(String id) {
    return new Album(id, "Same title", "Artist", "", "", null);
  }

  private Song song(String id) {
    return new Song(id, "Track", "Artist", "Same title", 180, null);
  }
}
