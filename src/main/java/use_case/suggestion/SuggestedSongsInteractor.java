package use_case.suggestion;

import entity.Song;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public final class SuggestedSongsInteractor {
  private static final int LIMIT = 30;
  private final SuggestedSongsDataAccessInterface source;

  public SuggestedSongsInteractor(SuggestedSongsDataAccessInterface source) {
    this.source = source;
  }

  public Result suggest(List<Song> playlistTracks) {
    final Set<String> existing = new HashSet<>();
    for (Song song : playlistTracks) {
      existing.add(song.getId());
      existing.add(recordingKey(song));
    }
    if (!playlistTracks.isEmpty()) {
      final List<Song> related = newSongs(source.relatedSongs(playlistTracks), existing);
      if (!related.isEmpty()) {
        return new Result(source.withTrackMetadata(related), true);
      }
    }
    return new Result(source.withTrackMetadata(newSongs(source.popularSongs(), existing)), false);
  }

  private List<Song> newSongs(List<Song> candidates, Set<String> existing) {
    final Set<String> seen = new HashSet<>(existing);
    return candidates.stream().filter(song -> seen.add(song.getId())
        && seen.add(recordingKey(song))).limit(LIMIT).collect(Collectors.toList());
  }

  private String recordingKey(Song song) {
    return (song.getTitle().trim() + "\n" + song.getArtist().trim()).toLowerCase(Locale.ROOT);
  }

  public static final class Result {
    private final List<Song> songs;
    private final boolean related;

    private Result(List<Song> songs, boolean related) {
      this.songs = Collections.unmodifiableList(songs);
      this.related = related;
    }

    public List<Song> getSongs() {
      return songs;
    }

    public boolean isRelated() {
      return related;
    }
  }
}
