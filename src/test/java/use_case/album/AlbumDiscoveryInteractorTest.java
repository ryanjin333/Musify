package use_case.album;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Album;
import entity.Song;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests album search and track retrieval independently of any external service. */
class AlbumDiscoveryInteractorTest {
  private final Album first = new Album("edition-1", "Album", "Artist", "2016", "US", null);
  private final Album second = new Album("edition-2", "Album", "Artist", "2017", "GB", null);
  private final Song one = new Song("musicbrainz:one", "First", "Artist", "Album", 120, null);
  private final Song two = new Song("musicbrainz:two", "Second", "Artist", "Album", 0, null);

  @Test
  void rejectsBlankSearchWithoutAccessingSource() {
    final SearchResult result = new SearchResult();
    final AlbumSearchInteractor interactor = new AlbumSearchInteractor((query, artist) -> {
      throw new AssertionError("Invalid query must not access source");
    }, result);
    interactor.execute("   ");
    assertEquals("Enter an album title to search.", result.error);
    interactor.execute(null);
    assertEquals("Enter an album title to search.", result.error);
    assertNull(result.albums);
  }

  @Test
  void trimsQueryAndPreservesDistinctEditionsInSourceOrder() {
    final SearchResult result = new SearchResult();
    final List<Album> source = new ArrayList<>(Arrays.asList(first, second));
    new AlbumSearchInteractor((query, artist) -> {
      assertEquals("Album", query);
      return source;
    }, result).execute("  Album  ");
    source.clear();
    assertEquals("Album", result.query);
    assertEquals(Arrays.asList(first, second), result.albums);
    assertThrows(UnsupportedOperationException.class, () -> result.albums.clear());
    assertNull(result.error);
  }

  @Test
  void trimsOptionalArtistBeforeAccessingSource() {
    final SearchResult result = new SearchResult();
    new AlbumSearchInteractor((query, artist) -> {
      assertEquals("Album", query);
      assertEquals("Artist", artist);
      return Collections.singletonList(first);
    }, result).execute(" Album ", " Artist ");
    assertEquals(Collections.singletonList(first), result.albums);
  }

  @Test
  void presentsEmptyAlbumSearchAsSuccess() {
    final SearchResult result = new SearchResult();
    new AlbumSearchInteractor((query, artist) -> Collections.emptyList(), result)
        .execute("Missing");
    assertTrue(result.albums.isEmpty());
    assertNull(result.error);
  }

  @Test
  void presentsAlbumSourceFailure() {
    final SearchResult result = new SearchResult();
    new AlbumSearchInteractor((query, artist) -> {
      throw new AlbumDiscoveryException(new IllegalStateException("Source unavailable"));
    }, result).execute("Album");
    assertEquals("Could not search for albums. Please try again.", result.error);
    assertNull(result.albums);
  }

  @Test
  void rejectsMissingAlbumWithoutAccessingSource() {
    final TracksResult result = new TracksResult();
    new AlbumTracksInteractor(album -> {
      throw new AssertionError("No selection must not access source");
    }, result).execute(null);
    assertEquals("Select an album to view its songs.", result.error);
    assertNull(result.songs);
  }

  @Test
  void loadsExactEditionAndPreservesTrackOrderAndMetadata() {
    final TracksResult result = new TracksResult();
    final List<Song> source = new ArrayList<>(Arrays.asList(two, one, two));
    new AlbumTracksInteractor(album -> {
      assertSame(second, album);
      return source;
    }, result).execute(second);
    source.clear();
    assertSame(second, result.album);
    assertEquals(Arrays.asList(two, one, two), result.songs);
    assertEquals(0, result.songs.get(0).getDurationSeconds());
    assertThrows(UnsupportedOperationException.class, () -> result.songs.clear());
    assertNull(result.error);
  }

  @Test
  void presentsEmptyTrackListAsSuccess() {
    final TracksResult result = new TracksResult();
    new AlbumTracksInteractor(album -> Collections.emptyList(), result).execute(first);
    assertSame(first, result.album);
    assertTrue(result.songs.isEmpty());
    assertNull(result.error);
  }

  @Test
  void presentsTrackSourceFailure() {
    final TracksResult result = new TracksResult();
    new AlbumTracksInteractor(album -> {
      throw new AlbumDiscoveryException(new IllegalStateException("Source unavailable"));
    }, result).execute(first);
    assertEquals("Could not load album songs. Please try again.", result.error);
    assertNull(result.songs);
  }

  private static final class SearchResult implements AlbumSearchOutputBoundary {
    private String query;
    private List<Album> albums;
    private String error;

    @Override
    public void prepareSuccessView(String title, List<Album> results) {
      query = title;
      albums = results;
    }

    @Override
    public void prepareFailView(String message) {
      error = message;
    }
  }

  private static final class TracksResult implements AlbumTracksOutputBoundary {
    private Album album;
    private List<Song> songs;
    private String error;

    @Override
    public void prepareSuccessView(Album selected, List<Song> tracks) {
      album = selected;
      songs = tracks;
    }

    @Override
    public void prepareFailView(String message) {
      error = message;
    }
  }
}
