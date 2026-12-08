package use_case.album;

/** Indicates that an album metadata operation could not be completed. */
public final class AlbumDiscoveryException extends Exception {
  /**
   * Creates a failure while preserving its underlying cause.
   *
   * @param cause the source failure
   */
  public AlbumDiscoveryException(Throwable cause) {
    super(cause);
  }
}
