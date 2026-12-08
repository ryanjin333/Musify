package interface_adapter.album;

import entity.Album;
import use_case.album.AlbumSearchInputBoundary;
import use_case.album.AlbumTracksInputBoundary;

/** Forwards album discovery actions to their respective use cases. */
public final class AlbumController {
  private final AlbumSearchInputBoundary search;
  private final AlbumTracksInputBoundary tracks;

  /** Creates a controller using separate search and track retrieval boundaries. */
  public AlbumController(AlbumSearchInputBoundary search, AlbumTracksInputBoundary tracks) {
    this.search = search;
    this.tracks = tracks;
  }

  public void search(String title, String artist) {
    search.execute(title, artist);
  }

  public void open(Album album) {
    tracks.execute(album);
  }
}
