package view;

import entity.Song;
import java.io.IOException;
import java.util.List;

/** Looks up linked streaming URLs for a saved song. */
@FunctionalInterface
public interface RecordingLinks {
  List<String> lookup(Song song) throws IOException;
}
