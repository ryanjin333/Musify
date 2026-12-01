package use_case.logout;

import use_case.StorageException;

/**
 * The Logout Interactor.
 */
public class LogoutInteractor implements LogoutInputBoundary {
    private final LogoutUserDataAccessInterface userDataAccessObject;
    private final LogoutOutputBoundary logoutPresenter;

    public LogoutInteractor(LogoutUserDataAccessInterface userDataAccessInterface,
                            LogoutOutputBoundary logoutOutputBoundary) {
        this.userDataAccessObject = userDataAccessInterface;
        this.logoutPresenter = logoutOutputBoundary;
    }

    @Override
    public void execute() {
        try {
            final String username = userDataAccessObject.getCurrentUsername();
            userDataAccessObject.setCurrentUsername(null);
            logoutPresenter.prepareSuccessView(new LogoutOutputData(username));
        }
        catch (StorageException exception) {
            logoutPresenter.prepareFailView("Could not clear your saved session. Please try again.");
        }
    }
}

