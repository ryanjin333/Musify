package use_case.suggestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Song;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class SuggestedSongsInteractorTest {
  private final Song saved = new Song("sample:ivy", "Ivy", "Frank Ocean", "Blonde", 249, null);
  private final Song duplicate = new Song("musicbrainz:ivy", "Ivy", "Frank Ocean", "Blonde",
      249, null);
  private final Song related = new Song("related", "Bad Habit", "Steve Lacy", "Gemini Rights",
      232, null);
  private final Song popular = new Song("chart", "Popular", "Another artist", "Album", 0, null);

  @Test
  void usesTheQuarterlyChartForEmptyPlaylists() {
    final SuggestedSongsInteractor.Result result = source(Collections.singletonList(related))
        .suggest(Collections.emptyList());

    assertEquals(Collections.singletonList(popular), result.getSongs());
    assertFalse(result.isRelated());
  }

  @Test
  void excludesTracksAlreadyInThePlaylistAcrossSources() {
    final SuggestedSongsInteractor.Result result = source(Arrays.asList(duplicate, related))
        .suggest(Collections.singletonList(saved));

    assertEquals(Collections.singletonList(related), result.getSongs());
    assertTrue(result.isRelated());
  }

  @Test
  void fallsBackToTheChartWhenThereAreNoNewRelatedTracks() {
    final SuggestedSongsInteractor.Result result = source(Collections.singletonList(duplicate))
        .suggest(Collections.singletonList(saved));

    assertEquals(Collections.singletonList(popular), result.getSongs());
    assertFalse(result.isRelated());
  }

  private SuggestedSongsInteractor source(List<Song> relatedSongs) {
    return new SuggestedSongsInteractor(new SuggestedSongsDataAccessInterface() {
      @Override
      public List<Song> popularSongs() {
        return Collections.singletonList(popular);
      }

      @Override
      public List<Song> relatedSongs(List<Song> playlistTracks) {
        return relatedSongs;
      }
    });
  }
}
