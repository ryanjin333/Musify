package data_access;

import entity.Playlist;
import entity.Song;
import use_case.search.SearchMode;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.stream.Collectors;

public final class SampleSongs {
  private static final String SAMPLE_ALBUM_PREFIX = "sample-album:";
  private static final Album CASE_STUDY = new Album("Daniel Caesar", "CASE STUDY 01",
      "release/fbca2693-b11f-401d-8e69-ae2787a41782");
  private static final Album BLONDE = new Album("Frank Ocean", "Blonde",
      "release-group/0da340a0-6ad7-4fc2-a272-6f94393a7831");
  private static final Album PND_TWO = new Album("PARTYNEXTDOOR", "PARTYNEXTDOOR TWO",
      "release-group/22b1d527-73da-4267-86ac-3be36219e2c7");
  private static final Album GRADUATION = new Album("Kanye West", "Graduation",
      "release-group/d44c50ad-61fd-3fce-95fc-27024d7f1d30");
  private static final Album TAKE_CARE = new Album("Drake", "Take Care",
      "release-group/47809021-4515-4215-beea-db3f5dfb6267");
  private static final Album SYRE = new Album("Jaden", "SYRE",
      "release-group/a74020b7-149e-4573-b743-1008950fa1d6");
  private static final Album NECTAR = new Album("Joji", "Nectar",
      "release/06549b4a-3c5a-43be-9819-82a15ec975a9");
  private static final Album IGOR = new Album("Tyler, the Creator", "IGOR",
      "release-group/0f1b9e07-b38b-4bba-9794-55e0924d7177");
  private static final Album GABRIEL = new Album("keshi", "GABRIEL",
      "release-group/34513978-0a8f-4e48-b47c-6a8694f227cb");
  private static final Album WHAT_COULD_GO_WRONG = new Album("Dominic Fike",
      "What Could Possibly Go Wrong",
      "release/c19d6afe-4c7f-4256-97d8-d39a60ab9549");
  private static final Album TAKE_TIME = new Album("Giveon",
      "When It’s All Said and Done… Take Time",
      "release-group/9dcb6a39-3b30-47c8-931a-533bb601dab8");

  private static final List<Album> ALBUMS = Arrays.asList(CASE_STUDY, BLONDE, PND_TWO,
      GRADUATION, TAKE_CARE, SYRE, NECTAR, IGOR, GABRIEL, WHAT_COULD_GO_WRONG, TAKE_TIME);

  private static final List<Song> SONGS = Collections.unmodifiableList(Arrays.asList(
      CASE_STUDY.song("cyanide", "CYANIDE", 195),
      BLONDE.song("pink-white", "Pink + White", 184),
      PND_TWO.song("her-way", "Her Way", 216),
      GRADUATION.song("flashing-lights", "Flashing Lights", "Kanye West feat. Dwele", 237),
      TAKE_CARE.song("marvins-room", "Marvins Room", 347),
      CASE_STUDY.song("entropy", "ENTROPY", 261),
      CASE_STUDY.song("love-again", "LOVE AGAIN", "Daniel Caesar & Brandy", 214),
      BLONDE.song("ivy", "Ivy", 249),
      BLONDE.song("nights", "Nights", 307),
      PND_TWO.song("east-liberty", "East Liberty", 172),
      PND_TWO.song("recognize", "Recognize", "PARTYNEXTDOOR feat. Drake", 311),
      GRADUATION.song("good-morning", "Good Morning", 195),
      GRADUATION.song("stronger", "Stronger", 312),
      TAKE_CARE.song("headlines", "Headlines", 235),
      TAKE_CARE.song("crew-love", "Crew Love", "Drake feat. The Weeknd", 208),
      SYRE.song("icon", "Icon", 220),
      SYRE.song("ninety", "Ninety", 468),
      SYRE.song("fallen", "Fallen", 262),
      SYRE.song("batman", "Batman", 184),
      SYRE.song("watch-me", "Watch Me", 154),
      NECTAR.song("gimme-love", "Gimme Love", 215),
      NECTAR.song("run", "Run", 195),
      NECTAR.song("sanctuary", "Sanctuary", 180),
      NECTAR.song("ew", "Ew", 207),
      NECTAR.song("daylight", "Daylight", "Joji & Diplo", 164),
      IGOR.song("earfquake", "EARFQUAKE", 190),
      IGOR.song("i-think", "I THINK", 212),
      IGOR.song("new-magic-wand", "NEW MAGIC WAND", 195),
      IGOR.song("gone-gone-thank-you", "GONE, GONE / THANK YOU", 375),
      IGOR.song("are-we-still-friends", "ARE WE STILL FRIENDS?", 265),
      GABRIEL.song("understand", "UNDERSTAND", 150),
      GABRIEL.song("touch", "TOUCH", 205),
      GABRIEL.song("limbo", "LIMBO", 212),
      WHAT_COULD_GO_WRONG.song("chicken-tenders", "Chicken Tenders", 170),
      WHAT_COULD_GO_WRONG.song("cancel-me", "Cancel Me", 137),
      WHAT_COULD_GO_WRONG.song("vampire", "Vampire", 186),
      TAKE_TIME.song("heartbreak-anniversary", "Heartbreak Anniversary", 198),
      TAKE_TIME.song("like-i-want-you", "Like I Want You", 225),
      TAKE_TIME.song("favorite-mistake", "Favorite Mistake", 173)));

  private static final Map<String, String> YOUTUBE_VIDEOS = Map.of(
      "sample:cyanide", "CYlP8KAW5Dc",
      "sample:pink-white", "9cHbvRUALrc",
      "sample:her-way", "UPMs7LgN1Pg",
      "sample:entropy", "bAd8QIErR04",
      "sample:vampire", "VjyL1Re1_iI",
      "sample:favorite-mistake", "I-r9zo5I38s",
      "sample:understand", "XxEKH34XhN0",
      "sample:earfquake", "ye3Rhb9ddWk");

  static String youtubeVideo(Song song) {
    if (isSampleSong(song)) {
      return YOUTUBE_VIDEOS.get(song.getId());
    }
    return SONGS.stream()
        .filter(sample -> sample.getTitle().equalsIgnoreCase(song.getTitle())
            && sample.getArtist().equalsIgnoreCase(song.getArtist()))
        .map(Song::getId)
        .filter(YOUTUBE_VIDEOS::containsKey)
        .map(YOUTUBE_VIDEOS::get)
        .findFirst().orElse(null);
  }

  static List<Song> searchPlayableSongs(String query, SearchMode mode) {
    final String[] terms = query.trim().toLowerCase(Locale.ROOT).split("\\s+");
    return SONGS.stream()
        .filter(song -> YOUTUBE_VIDEOS.containsKey(song.getId()))
        .filter(song -> matches(song, terms, mode))
        .collect(Collectors.toList());
  }

  private static boolean matches(Song song, String[] terms, SearchMode mode) {
    final String title = song.getTitle().toLowerCase(Locale.ROOT);
    final String artist = song.getArtist().toLowerCase(Locale.ROOT);
    return Arrays.stream(terms).allMatch(term ->
        (mode != SearchMode.ARTIST && title.contains(term))
            || (mode != SearchMode.TITLE && artist.contains(term)));
  }

  static List<entity.Album> searchAlbums(String title, String artist) {
    final String titleQuery = title.toLowerCase(Locale.ROOT);
    final String artistQuery = artist == null ? "" : artist.trim().toLowerCase(Locale.ROOT);
    return ALBUMS.stream()
        .filter(album -> album.title.toLowerCase(Locale.ROOT).contains(titleQuery)
            && album.artist.toLowerCase(Locale.ROOT).contains(artistQuery))
        .map(Album::summary)
        .collect(Collectors.toList());
  }

  static boolean isSampleSong(Song song) {
    return song.getId().startsWith("sample:");
  }

  static boolean isSampleAlbum(entity.Album album) {
    return album.getId().startsWith(SAMPLE_ALBUM_PREFIX);
  }

  static List<Song> albumTracks(entity.Album album) {
    if (ALBUMS.stream().noneMatch(sample -> sample.title.equalsIgnoreCase(album.getTitle())
        && sample.artist.equalsIgnoreCase(album.getArtist()))) {
      return Collections.emptyList();
    }
    return SONGS.stream()
        .filter(song -> album.getTitle().equalsIgnoreCase(song.getAlbum()))
        .collect(Collectors.toList());
  }

  private SampleSongs() {
  }

  public static List<Song> all() {
    return SONGS;
  }

  static Playlist initialPlaylist() {
    return new Playlist("Sample Playlist", SONGS.subList(0, 2));
  }

  private static final class Album {
    private final String id;
    private final String artist;
    private final String title;
    private final URI artwork;

    Album(String artist, String title, String release) {
      id = SAMPLE_ALBUM_PREFIX + release;
      this.artist = artist;
      this.title = title;
      artwork = URI.create("https://coverartarchive.org/" + release + "/front-250");
    }

    entity.Album summary() {
      return new entity.Album(id, title, artist, "", "", artwork);
    }

    Song song(String id, String name, int seconds) {
      return song(id, name, artist, seconds);
    }

    Song song(String id, String name, String creditedArtist, int seconds) {
      return new Song("sample:" + id, name, creditedArtist, title, seconds, artwork);
    }
  }
}
