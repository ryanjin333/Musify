package util;

import java.net.URI;
import java.util.regex.Pattern;

/** Extracts video IDs from YouTube watch and share links. */
public final class YouTubeLink {
  private static final Pattern VIDEO_ID = Pattern.compile("[A-Za-z0-9_-]{11}");

  private YouTubeLink() {
  }

  public static String videoId(String input) {
    if (VIDEO_ID.matcher(input).matches()) {
      return input;
    }
    try {
      final URI url = URI.create(input);
      if (!"https".equalsIgnoreCase(url.getScheme())) {
        return null;
      }
      final String host = url.getHost();
      final String path = url.getPath();
      if ("youtu.be".equalsIgnoreCase(host)) {
        return checkedId(path.substring(1));
      }
      if ("youtube.com".equalsIgnoreCase(host) || "www.youtube.com".equalsIgnoreCase(host)
          || "m.youtube.com".equalsIgnoreCase(host) || "music.youtube.com".equalsIgnoreCase(host)) {
        if ("/watch".equals(path) && url.getRawQuery() != null) {
          for (String parameter : url.getRawQuery().split("&")) {
            if (parameter.startsWith("v=")) {
              return checkedId(parameter.substring(2));
            }
          }
        }
      }
    } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) {
      return null;
    }
    return null;
  }

  private static String checkedId(String candidate) {
    return VIDEO_ID.matcher(candidate).matches() ? candidate : null;
  }
}
