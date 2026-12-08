package entity;

import java.net.URI;
import java.util.Objects;

public final class Song {
  private final String id;
  private final String title;
  private final String artist;
  private final String album;
  private final String releaseYear;
  private final int durationSeconds;
  private final URI artwork;

  public Song(String id, String title, String artist, String album, int durationSeconds,
      URI artwork) {
    this(id, title, artist, album, durationSeconds, artwork, "");
  }

  public Song(String id, String title, String artist, String album, int durationSeconds,
      URI artwork, String releaseYear) {
    this.id = Objects.requireNonNull(id);
    this.title = Objects.requireNonNull(title);
    this.artist = Objects.requireNonNull(artist);
    this.album = Objects.requireNonNull(album);
    this.durationSeconds = durationSeconds;
    this.artwork = artwork;
    this.releaseYear = Objects.requireNonNull(releaseYear);
  }

  public String getId() {
    return id;
  }

  public String getTitle() {
    return title;
  }

  public String getArtist() {
    return artist;
  }

  public String getAlbum() {
    return album;
  }

  public String getReleaseYear() {
    return releaseYear;
  }

  public int getDurationSeconds() {
    return durationSeconds;
  }

  public URI getArtwork() {
    return artwork;
  }
}
