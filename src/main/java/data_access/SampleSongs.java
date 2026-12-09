package data_access;

import entity.Playlist;
import entity.Song;
import java.net.URI;
import java.util.List;

public final class SampleSongs {
  private static final String ARTWORK = "https://image-cdn-ak.spotifycdn.com/image/";
  private static final List<Song> DEMO_TRACKS = List.of(
      new Song("spotify:track:7lmsi1pVDa3HnfeinsL89t", "CYANIDE", "Daniel Caesar", "CASE STUDY 01",
          195, URI.create(ARTWORK + "ab67616d00001e02969c21ea34fe372a3e468947"), "2019"),
      new Song("spotify:track:7eqoqGkKwgOaWNNHx90uEZ", "Nights", "Frank Ocean", "Blonde",
          307, URI.create(ARTWORK + "ab67616d00001e02c5649add07ed3720be9d5526"), "2016"),
      new Song("spotify:track:4rHIfYRQw6ittRQXAlurk0", "Favorite Mistake", "GIVĒON", "TAKE TIME",
          173, URI.create(ARTWORK + "ab67616d00001e0290fb297f6a608911e7aaf760"), "2020"));

  private SampleSongs() {
  }

  static Playlist initialPlaylist() {
    return new Playlist("Demo Playlist", DEMO_TRACKS);
  }

  /** Links demo tracks from older Musify libraries to the same Spotify recordings. */
  public static String spotifyUriForLegacyDemo(String id) {
    switch (id) {
      case "sample:cyanide":
      case "youtube:Jnm3ukzmJe4":
        return DEMO_TRACKS.get(0).getId();
      case "sample:nights":
      case "youtube:Fx3b85eDQvw":
        return DEMO_TRACKS.get(1).getId();
      case "sample:favorite-mistake":
      case "youtube:Yeo9EW8Lf3M":
        return DEMO_TRACKS.get(2).getId();
      default:
        return "";
    }
  }
}
