package data_access;

import entity.Playlist;
import entity.Song;
import entity.UserFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.StorageException;
import use_case.login.LoginInputData;
import use_case.login.LoginInteractor;
import use_case.login.LoginOutputBoundary;
import use_case.login.LoginOutputData;
import use_case.logout.LogoutInteractor;
import use_case.logout.LogoutOutputBoundary;
import use_case.logout.LogoutOutputData;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class LocalPersistenceTest {
    @TempDir
    Path directory;

    @Test
    void restoresMigratedAccountsAndClearsRememberedSessionOnLogout() throws Exception {
        final Path legacy = directory.resolve("users.csv");
        Files.write(legacy, "username,password\nAlice,example-password\n".getBytes(StandardCharsets.UTF_8));
        final Path accounts = directory.resolve("app").resolve("users.csv");
        final UserFactory users = new UserFactory();
        final LoginResult result = new LoginResult();

        final FileUserDataAccessObject first = new FileUserDataAccessObject(accounts, legacy, users);
        final LoginInteractor initialLogin = new LoginInteractor(first, result);
        initialLogin.execute(new LoginInputData("Alice", "wrong"));
        assertNull(first.getCurrentUsername());
        initialLogin.execute(new LoginInputData("Alice", "example-password"));
        assertEquals("Alice", result.username);
        assertEquals("Alice", new String(Files.readAllBytes(accounts.resolveSibling("session")),
                StandardCharsets.UTF_8));

        Files.delete(legacy);
        final FileUserDataAccessObject reopened = new FileUserDataAccessObject(accounts, legacy, users);
        result.username = null;
        new LoginInteractor(reopened, result).resumeSession();
        assertEquals("Alice", result.username);

        new LogoutInteractor(reopened, new LogoutOutputBoundary() {
            @Override
            public void prepareSuccessView(LogoutOutputData outputData) {
                assertEquals("Alice", outputData.getUsername());
            }

            @Override
            public void prepareFailView(String error) {
                fail(error);
            }
        }).execute();
        result.username = null;
        final FileUserDataAccessObject afterLogout = new FileUserDataAccessObject(accounts, legacy, users);
        new LoginInteractor(afterLogout, result).resumeSession();
        assertNull(result.username);
        assertTrue(afterLogout.existsByName("Alice"));
    }

    @Test
    void restoresPlaylistIdentityOrderAndSongsAndPreservesAnEmptyLibrary() {
        final Path playlists = directory.resolve("playlists");
        final FilePlaylistDataAccessObject first = new FilePlaylistDataAccessObject(playlists);
        final String owner = "../owner";
        final Playlist sample = first.findAll(owner).get(0);
        final Song track = new Song("demo:one", "Song", "Artist", "Album", 195, URI.create("https://example.com/a.jpg"));
        final Playlist created = new Playlist("Road Trip", Collections.singletonList(track));
        first.save(owner, created);

        final FilePlaylistDataAccessObject reopened = new FilePlaylistDataAccessObject(playlists);
        assertEquals(sample.getId(), reopened.findAll(owner).get(0).getId());
        final Playlist restored = reopened.findAll(owner).get(1);
        assertEquals(created.getId(), restored.getId());
        assertEquals("Road Trip", restored.getName());
        final Song saved = restored.getTracks().get(0);
        assertEquals(track.getId(), saved.getId());
        assertEquals(track.getArtwork(), saved.getArtwork());
        assertEquals(track.getDurationSeconds(), saved.getDurationSeconds());
        assertEquals(1, reopened.findAll("other").size());

        reopened.save(owner, restored.withName("Weekend").withTracks(Collections.emptyList()));
        reopened.delete(owner, sample.getId());
        final FilePlaylistDataAccessObject changed = new FilePlaylistDataAccessObject(playlists);
        assertEquals("Weekend", changed.findAll(owner).get(0).getName());
        assertTrue(changed.findAll(owner).get(0).getTracks().isEmpty());
        changed.delete(owner, created.getId());
        assertTrue(new FilePlaylistDataAccessObject(playlists).findAll(owner).isEmpty());
    }

    @Test
    void initializesAndPersistsTheThreeDemoSongs() {
        final Path playlists = directory.resolve("playlists");
        final Playlist demo = new FilePlaylistDataAccessObject(playlists).findAll("new-user").get(0);
        assertEquals("Demo Playlist", demo.getName());
        assertEquals(List.of("CYANIDE", "Nights", "Favorite Mistake"), demo.getTracks().stream()
                .map(Song::getTitle).collect(Collectors.toList()));
        assertTrue(demo.getTracks().stream().allMatch(song ->
                YouTubeMusicSearchDataAccessObject.savedVideoId(song) != null));
        final Playlist reopened = new FilePlaylistDataAccessObject(playlists).findAll("new-user").get(0);
        assertEquals(demo.getId(), reopened.getId());
        assertEquals(demo.getTracks().get(1).getId(), reopened.getTracks().get(1).getId());
    }

    @Test
    void doesNotOverwriteAnUnreadableLibrary() throws Exception {
        final Path playlists = directory.resolve("playlists");
        final FilePlaylistDataAccessObject storage = new FilePlaylistDataAccessObject(playlists);
        storage.findAll("owner");
        final Path library = playlists.resolve(UUID.nameUUIDFromBytes("owner".getBytes(StandardCharsets.UTF_8)) + ".json");
        final byte[] corrupted = "invalid json".getBytes(StandardCharsets.UTF_8);
        Files.write(library, corrupted);

        assertThrows(StorageException.class, () -> storage.save("owner", new Playlist("New", Collections.emptyList())));
        assertArrayEquals(corrupted, Files.readAllBytes(library));
    }

    private static final class LoginResult implements LoginOutputBoundary {
        private String username;

        @Override
        public void prepareSuccessView(LoginOutputData outputData) {
            username = outputData.getUsername();
        }

        @Override
        public void prepareFailView(String error) {
            assertTrue(error.startsWith("Incorrect password"));
        }
    }
}
