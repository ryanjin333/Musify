package data_access;

import entity.Playlist;
import entity.Song;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import use_case.StorageException;
import use_case.playlist.PlaylistDataAccessInterface;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class FilePlaylistDataAccessObject implements PlaylistDataAccessInterface {
    private final Path directory;

    public FilePlaylistDataAccessObject(Path directory) {
        this.directory = directory;
    }

    @Override
    public synchronized List<Playlist> findAll(String username) {
        final Path file = fileFor(username);
        final Optional<String> saved = LocalDataFiles.read(file);
        if (!saved.isPresent()) {
            final List<Playlist> firstLibrary = new ArrayList<>();
            firstLibrary.add(SampleSongs.initialPlaylist());
            write(file, firstLibrary);
            return firstLibrary;
        }

        try {
            final List<Playlist> playlists = new ArrayList<>();
            final JSONArray data = new JSONArray(saved.get());
            for (int i = 0; i < data.length(); i++) {
                final JSONObject playlist = data.getJSONObject(i);
                final JSONArray songs = playlist.getJSONArray("songs");
                final List<Song> tracks = new ArrayList<>();
                for (int j = 0; j < songs.length(); j++) {
                    final JSONObject song = songs.getJSONObject(j);
                    final URI cover = song.isNull("artwork") ? null : URI.create(song.getString("artwork"));
                    tracks.add(new Song(song.getString("id"), song.getString("title"), song.getString("artist"),
                            song.getString("album"), song.getInt("seconds"), cover));
                }
                playlists.add(new Playlist(UUID.fromString(playlist.getString("id")), playlist.getString("name"), tracks));
            }
            return playlists;
        }
        catch (JSONException | IllegalArgumentException exception) {
            throw new StorageException(exception);
        }
    }

    @Override
    public synchronized void save(String username, Playlist playlist) {
        final List<Playlist> playlists = findAll(username);
        for (int i = 0; i < playlists.size(); i++) {
            if (playlists.get(i).getId().equals(playlist.getId())) {
                playlists.set(i, playlist);
                write(fileFor(username), playlists);
                return;
            }
        }
        playlists.add(playlist);
        write(fileFor(username), playlists);
    }

    @Override
    public synchronized void delete(String username, UUID playlistId) {
        final List<Playlist> playlists = findAll(username);
        if (playlists.removeIf(playlist -> playlist.getId().equals(playlistId))) {
            write(fileFor(username), playlists);
        }
    }

    private Path fileFor(String username) {
        final UUID key = UUID.nameUUIDFromBytes(username.getBytes(StandardCharsets.UTF_8));
        return directory.resolve(key + ".json");
    }

    private static void write(Path file, List<Playlist> playlists) {
        final JSONArray data = new JSONArray();
        for (Playlist playlist : playlists) {
            final JSONArray songs = new JSONArray();
            for (Song song : playlist.getTracks()) {
                songs.put(new JSONObject()
                        .put("id", song.getId()).put("title", song.getTitle()).put("artist", song.getArtist())
                        .put("album", song.getAlbum()).put("seconds", song.getDurationSeconds())
                        .put("artwork", song.getArtwork() == null ? JSONObject.NULL : song.getArtwork().toString()));
            }
            data.put(new JSONObject().put("id", playlist.getId().toString())
                    .put("name", playlist.getName()).put("songs", songs));
        }
        LocalDataFiles.write(file, data.toString());
    }
}
