package interface_adapter.album;

import entity.Album;
import entity.Song;
import java.util.List;
import java.util.function.Consumer;
import use_case.album.AlbumSearchOutputBoundary;
import use_case.album.AlbumTracksOutputBoundary;

/** Dispatches both album discovery outcomes to the owning UI thread. */
public final class AlbumPresenter implements AlbumSearchOutputBoundary, AlbumTracksOutputBoundary {
  private final AlbumViewModel model;
  private final Consumer<Runnable> dispatch;

  /** Creates a presenter with an injected presentation dispatcher. */
  public AlbumPresenter(AlbumViewModel model, Consumer<Runnable> dispatch) {
    this.model = model;
    this.dispatch = dispatch;
  }

  @Override
  public void prepareSuccessView(String query, List<Album> albums) {
    dispatch.accept(() -> model.showAlbums(albums));
  }

  @Override
  public void prepareSuccessView(Album album, List<Song> songs) {
    dispatch.accept(() -> model.showTracks(album, songs));
  }

  @Override
  public void prepareFailView(String error) {
    dispatch.accept(() -> model.showError(error));
  }
}
