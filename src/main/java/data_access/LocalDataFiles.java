package data_access;

import use_case.StorageException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Optional;

final class LocalDataFiles {
    private LocalDataFiles() {
    }

    static Optional<String> read(Path path) {
        try {
            return Optional.of(new String(Files.readAllBytes(path), StandardCharsets.UTF_8));
        }
        catch (NoSuchFileException exception) {
            return Optional.empty();
        }
        catch (IOException exception) {
            throw new StorageException(exception);
        }
    }

    static void write(Path path, String contents) {
        final Path directory = path.toAbsolutePath().getParent();
        try {
            final boolean posix = path.getFileSystem().supportedFileAttributeViews().contains("posix");
            if (posix) {
                Files.createDirectories(directory, PosixFilePermissions.asFileAttribute(
                        PosixFilePermissions.fromString("rwx------")));
            }
            else {
                Files.createDirectories(directory);
            }
            final Path pending = Files.createTempFile(directory, ".musify-", ".tmp");
            try {
                Files.write(pending, contents.getBytes(StandardCharsets.UTF_8));
                Files.move(pending, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
            finally {
                Files.deleteIfExists(pending);
            }
        }
        catch (IOException exception) {
            throw new StorageException(exception);
        }
    }

    static void delete(Path path) {
        try {
            Files.deleteIfExists(path);
        }
        catch (IOException exception) {
            throw new StorageException(exception);
        }
    }
}
