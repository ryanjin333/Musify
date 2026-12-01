package data_access;

import entity.Song;

import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class SampleSongs {
    private SampleSongs() {
    }

    public static List<Song> all() {
        return Collections.unmodifiableList(Arrays.asList(
                song("cyanide", "CYANIDE", "Daniel Caesar", "CASE STUDY 01", 195,
                        "release/fbca2693-b11f-401d-8e69-ae2787a41782"),
                song("pink-white", "Pink + White", "Frank Ocean", "Blonde", 184,
                        "release-group/0da340a0-6ad7-4fc2-a272-6f94393a7831"),
                song("her-way", "Her Way", "PARTYNEXTDOOR", "PARTYNEXTDOOR TWO", 216,
                        "release-group/22b1d527-73da-4267-86ac-3be36219e2c7"),
                song("flashing-lights", "Flashing Lights", "Kanye West feat. Dwele", "Graduation", 237,
                        "release-group/d44c50ad-61fd-3fce-95fc-27024d7f1d30"),
                song("marvins-room", "Marvins Room", "Drake", "Take Care", 347,
                        "release-group/47809021-4515-4215-beea-db3f5dfb6267")));
    }

    private static Song song(String id, String title, String artist, String album, int seconds, String release) {
        return new Song("sample:" + id, title, artist, album, seconds,
                URI.create("https://coverartarchive.org/" + release + "/front-250"));
    }
}
