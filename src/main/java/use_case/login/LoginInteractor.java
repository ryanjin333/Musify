package use_case.login;

import entity.User;
import use_case.StorageException;

/**
 * The Login Interactor.
 */
public class LoginInteractor implements LoginInputBoundary {
    private final LoginUserDataAccessInterface userDataAccessObject;
    private final LoginOutputBoundary loginPresenter;

    public LoginInteractor(LoginUserDataAccessInterface userDataAccessInterface,
                           LoginOutputBoundary loginOutputBoundary) {
        this.userDataAccessObject = userDataAccessInterface;
        this.loginPresenter = loginOutputBoundary;
    }

    @Override
    public void execute(LoginInputData loginInputData) {
        final String username = loginInputData.getUsername();
        final String password = loginInputData.getPassword();
        final User user = userDataAccessObject.get(username);
        if (user == null) {
            loginPresenter.prepareFailView(username + ": Account does not exist.");
        }
        else if (!password.equals(user.getPassword())) {
            loginPresenter.prepareFailView("Incorrect password for \"" + username + "\".");
        }
        else {
            try {
                userDataAccessObject.setCurrentUsername(username);
                loginPresenter.prepareSuccessView(new LoginOutputData(username));
            }
            catch (StorageException exception) {
                loginPresenter.prepareFailView("Could not save your session. Check that Musify can write to its data folder.");
            }
        }
    }

    @Override
    public void resumeSession() {
        try {
            final String username = userDataAccessObject.getCurrentUsername();
            if (username != null && userDataAccessObject.existsByName(username)) {
                loginPresenter.prepareSuccessView(new LoginOutputData(username));
            }
        }
        catch (StorageException exception) {
            loginPresenter.prepareFailView("Could not restore your session. Please sign in again.");
        }
    }
}
