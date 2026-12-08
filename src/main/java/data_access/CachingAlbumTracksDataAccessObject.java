package data_access;

import entity.Album;
import entity.Song;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import use_case.album.AlbumDiscoveryException;
import use_case.album.AlbumTracksDataAccessInterface;

/** A bounded, process-local proxy for successfully retrieved album track metadata. */
public final class CachingAlbumTracksDataAccessObject implements AlbumTracksDataAccessInterface {
  private static final int DEFAULT_CAPACITY = 32;
  private final AlbumTracksDataAccessInterface delegate;
  private final int capacity;
  private final Map<String, List<Song>> cache = new LinkedHashMap<>(16, 0.75f, true);

  /**
   * Creates a proxy using the default cache capacity.
   *
   * @param delegate the underlying album track source
   */
  public CachingAlbumTracksDataAccessObject(AlbumTracksDataAccessInterface delegate) {
    this(delegate, DEFAULT_CAPACITY);
  }

  CachingAlbumTracksDataAccessObject(AlbumTracksDataAccessInterface delegate, int capacity) {
    this.delegate = Objects.requireNonNull(delegate);
    if (capacity <= 0) {
      throw new IllegalArgumentException("Cache capacity must be positive.");
    }
    this.capacity = capacity;
  }

  @Override
  public synchronized List<Song> loadTracks(Album album) throws AlbumDiscoveryException {
    final String id = album.getId();
    final List<Song> cached = cache.get(id);
    if (cached != null) {
      return cached;
    }

    // A failed delegation leaves the cache unchanged so a later request can try again.
    final List<Song> loaded = Collections.unmodifiableList(
        new ArrayList<>(delegate.loadTracks(album)));
    // A partial bundled track list must not replace the full remote edition in the cache.
    if (!SampleSongs.isSampleAlbum(album) && loaded.stream().anyMatch(SampleSongs::isSampleSong)) {
      return loaded;
    }
    cache.put(id, loaded);
    if (cache.size() > capacity) {
      cache.remove(cache.keySet().iterator().next());
    }
    return loaded;
  }
}
