package data_access;

import entity.User;
import entity.UserFactory;
import use_case.change_password.ChangePasswordUserDataAccessInterface;
import use_case.login.LoginUserDataAccessInterface;
import use_case.logout.LogoutUserDataAccessInterface;
import use_case.signup.SignupUserDataAccessInterface;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * DAO for user data implemented using a File to persist the data.
 */
public class FileUserDataAccessObject implements SignupUserDataAccessInterface,
                                                 LoginUserDataAccessInterface,
                                                 ChangePasswordUserDataAccessInterface,
                                                 LogoutUserDataAccessInterface {
    private static final String HEADER = "username,password";
    private final Path accountsFile;
    private final Path sessionFile;
    private final Map<String, User> accounts = new LinkedHashMap<>();

    public FileUserDataAccessObject(String csvPath, UserFactory userFactory) {
        this(Paths.get(csvPath).toAbsolutePath(), null, userFactory);
    }

    public FileUserDataAccessObject(Path accountsFile, Path legacyAccounts, UserFactory userFactory) {
        this.accountsFile = accountsFile;
        this.sessionFile = accountsFile.resolveSibling("session");
        final String contents = LocalDataFiles.read(accountsFile).orElseGet(() -> {
            final String initial = legacyAccounts == null ? HEADER
                    : LocalDataFiles.read(legacyAccounts).orElse(HEADER);
            LocalDataFiles.write(accountsFile, initial);
            return initial;
        });
        final String[] rows = contents.split("\\r?\\n");
        if (!HEADER.equals(rows[0])) {
            throw new IllegalStateException("Invalid account file header.");
        }
        for (int index = 1; index < rows.length; index++) {
            final String[] fields = rows[index].split(",", 2);
            if (fields.length != 2) {
                throw new IllegalStateException("Invalid account file row.");
            }
            final User user = userFactory.create(fields[0], fields[1]);
            accounts.put(user.getName(), user);
        }
    }

    @Override
    public void save(User user) {
        final Map<String, User> updated = new LinkedHashMap<>(accounts);
        updated.put(user.getName(), user);
        final StringBuilder contents = new StringBuilder(HEADER).append('\n');
        for (User account : updated.values()) {
            contents.append(account.getName()).append(',').append(account.getPassword()).append('\n');
        }
        LocalDataFiles.write(accountsFile, contents.toString());
        accounts.put(user.getName(), user);
    }

    @Override
    public User get(String username) {
        return accounts.get(username);
    }

    @Override
    public void setCurrentUsername(String name) {
        if (name == null) {
            LocalDataFiles.delete(sessionFile);
        }
        else {
            LocalDataFiles.write(sessionFile, name);
        }
    }

    @Override
    public String getCurrentUsername() {
        return LocalDataFiles.read(sessionFile).orElse(null);
    }

    @Override
    public boolean existsByName(String identifier) {
        return accounts.containsKey(identifier);
    }

    @Override
    public void changePassword(User user) {
        save(user);
    }
}
