package data_access;

import entity.Song;
import java.util.List;
import use_case.search.SearchException;

/** Manually verifies that live API results can be converted to Musify songs. */
public final class MusicBrainzSearchProbe {
  private static final int DISPLAY_LIMIT = 5;

  private MusicBrainzSearchProbe() {
  }

  /**
   * Searches for a song title or artist and prints a few converted results.
   *
   * @param args optional search text; defaults to Pink + White
   * @throws SearchException if the search cannot be completed
   */
  public static void main(String[] args) throws SearchException {
    final String query = args.length == 0 ? "Pink + White" : String.join(" ", args);
    final MusicBrainzSearchDataAccessObject dao =
        new MusicBrainzSearchDataAccessObject(new MusicBrainzClient());
    final List<Song> songs = dao.searchSongs(query);
    System.out.println("Musify song search: " + query);
    System.out.println("Songs returned: " + songs.size());
    for (int i = 0; i < Math.min(DISPLAY_LIMIT, songs.size()); i++) {
      final Song song = songs.get(i);
      System.out.println(song.getTitle() + " | " + song.getArtist() + " | " + song.getAlbum());
      System.out.println("ID: " + song.getId() + ", duration (s): " + song.getDurationSeconds());
      System.out.println("Cover: " + song.getArtwork());
    }
  }
}
