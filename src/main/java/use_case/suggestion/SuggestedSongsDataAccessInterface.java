package use_case.suggestion;

import entity.Song;
import java.util.List;

public interface SuggestedSongsDataAccessInterface {
  List<Song> popularSongs();

  List<Song> relatedSongs(List<Song> playlistTracks);

  default List<Song> withTrackMetadata(List<Song> songs) {
    return songs;
  }
}
