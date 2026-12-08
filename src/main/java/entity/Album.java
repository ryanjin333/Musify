package entity;

import java.net.URI;
import java.util.Objects;

/** A discoverable album edition whose track list can be retrieved separately. */
public final class Album {
  private final String id;
  private final String title;
  private final String artist;
  private final String releaseDate;
  private final String country;
  private final URI artwork;

  /**
   * Creates an album summary; unknown date and country may be empty strings.
   *
   * @param id source-specific identifier of the edition
   * @param title album title
   * @param artist credited artist
   * @param releaseDate release date, possibly partial or empty
   * @param country release country, possibly empty
   * @param artwork optional artwork URI
   */
  public Album(String id, String title, String artist, String releaseDate, String country,
      URI artwork) {
    this.id = Objects.requireNonNull(id);
    this.title = Objects.requireNonNull(title);
    this.artist = Objects.requireNonNull(artist);
    this.releaseDate = Objects.requireNonNull(releaseDate);
    this.country = Objects.requireNonNull(country);
    this.artwork = artwork;
    if (id.trim().isEmpty() || title.trim().isEmpty()) {
      throw new IllegalArgumentException("Album identifier and title must not be blank.");
    }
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

  public String getReleaseDate() {
    return releaseDate;
  }

  public String getCountry() {
    return country;
  }

  public URI getArtwork() {
    return artwork;
  }
}
