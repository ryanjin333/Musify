package interface_adapter.playlist;

import entity.Song;
import java.util.UUID;
import use_case.playlist.PlaylistInputBoundary;

public class PlaylistController {
  private final PlaylistInputBoundary interactor;

  public PlaylistController(PlaylistInputBoundary interactor) {
    this.interactor = interactor;
  }

  public void load(String username) {
    interactor.load(username);
  }

  public void create(String username, String name) {
    interactor.create(username, name);
  }

  public void rename(String username, UUID playlistId, String name) {
    interactor.rename(username, playlistId, name);
  }

  public void delete(String username, UUID playlistId) {
    interactor.delete(username, playlistId);
  }
  public void addSong(String username, UUID playlistId, Song song) {
    interactor.addSong(username, playlistId, song);
  }

  public void removeSong(String username, UUID playlistId, String songId) {
    interactor.removeSong(username, playlistId, songId);
  }
}
