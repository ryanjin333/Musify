package data_access;

import entity.Album;
import entity.Song;
import java.util.List;
import use_case.album.AlbumDiscoveryException;

/** Optional manual live-API probe, not an automated test. */
public final class MusicBrainzAlbumProbe {
  private MusicBrainzAlbumProbe() {
  }

  /**
   * Searches for an album and lists tracks from the first returned edition.
   *
   * @param args optional album title (defaults to Blonde)
   * @throws AlbumDiscoveryException if MusicBrainz retrieval fails
   */
  public static void main(String[] args) throws AlbumDiscoveryException {
    final MusicBrainzAlbumDataAccessObject dao =
        new MusicBrainzAlbumDataAccessObject(new MusicBrainzClient());
    final String query = args.length == 0 ? "CASE STUDY 01" : String.join(" ", args);
    final List<Album> albums = dao.searchAlbums(query);
    System.out.println("Album editions for " + query + ": " + albums.size());
    for (Album album : albums) {
      System.out.println(album.getTitle() + " | " + album.getArtist() + " | "
          + album.getReleaseDate() + " | " + album.getCountry() + " | " + album.getId());
    }
    if (!albums.isEmpty()) {
      final Album selected = albums.get(0);
      System.out.println("Tracks for " + selected.getTitle() + " / " + selected.getArtist());
      final List<Song> songs = dao.loadTracks(selected);
      for (int i = 0; i < songs.size(); i++) {
        final Song song = songs.get(i);
        System.out.println((i + 1) + ". " + song.getTitle() + " | " + song.getArtist()
            + " | " + song.getDurationSeconds() + " seconds | " + song.getId());
      }
    }
  }
}
