package view;

import java.io.IOException;
import java.util.List;

/** Looks up linked streaming URLs by MusicBrainz recording ID. */
@FunctionalInterface
public interface RecordingLinks {
  List<String> lookup(String recordingId) throws IOException;
}
