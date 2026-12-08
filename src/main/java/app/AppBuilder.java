package app;

import data_access.CachingAlbumTracksDataAccessObject;
import data_access.FileUserDataAccessObject;
import data_access.FilePlaylistDataAccessObject;
import data_access.SampleSongs;
import data_access.MusicBrainzClient;
import data_access.MusicBrainzAlbumDataAccessObject;
import data_access.MusicBrainzSearchDataAccessObject;
import entity.UserFactory;
import interface_adapter.ViewManagerModel;
import interface_adapter.album.AlbumController;
import interface_adapter.album.AlbumPresenter;
import interface_adapter.album.AlbumViewModel;
import interface_adapter.logged_in.ChangePasswordController;
import interface_adapter.logged_in.ChangePasswordPresenter;
import interface_adapter.logged_in.LoggedInViewModel;
import interface_adapter.login.LoginController;
import interface_adapter.login.LoginPresenter;
import interface_adapter.login.LoginViewModel;
import interface_adapter.logout.LogoutController;
import interface_adapter.logout.LogoutPresenter;
import interface_adapter.playlist.PlaylistController;
import interface_adapter.playlist.PlaylistPresenter;
import interface_adapter.playlist.PlaylistViewModel;
import interface_adapter.search.SearchController;
import interface_adapter.search.SearchPresenter;
import interface_adapter.search.SearchViewModel;
import interface_adapter.shuffle.ShuffleController;
import interface_adapter.shuffle.ShufflePresenter;
import interface_adapter.signup.SignupController;
import interface_adapter.signup.SignupPresenter;
import interface_adapter.signup.SignupViewModel;
import use_case.album.AlbumSearchInteractor;
import use_case.album.AlbumTracksInteractor;
import use_case.change_password.ChangePasswordInputBoundary;
import use_case.change_password.ChangePasswordInteractor;
import use_case.change_password.ChangePasswordOutputBoundary;
import use_case.login.LoginInputBoundary;
import use_case.login.LoginInteractor;
import use_case.login.LoginOutputBoundary;
import use_case.logout.LogoutInputBoundary;
import use_case.logout.LogoutInteractor;
import use_case.logout.LogoutOutputBoundary;
import use_case.playlist.PlaylistInteractor;
import use_case.search.SearchInteractor;
import use_case.shuffle.ShuffleInteractor;
import use_case.signup.SignupInputBoundary;
import use_case.signup.SignupInteractor;
import use_case.signup.SignupOutputBoundary;
import view.LoggedInView;
import view.LoginView;
import view.PlaylistView;
import view.SignupView;
import view.ViewManager;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.nio.file.Paths;

public class AppBuilder {
    private final JPanel cardPanel = new JPanel();
    private final CardLayout cardLayout = new CardLayout();
    final UserFactory userFactory = new UserFactory();
    final ViewManagerModel viewManagerModel = new ViewManagerModel();
    ViewManager viewManager = new ViewManager(cardPanel, cardLayout, viewManagerModel);

    private final Path storageDirectory;
    private final FileUserDataAccessObject userDataAccessObject;

    private SignupView signupView;
    private SignupViewModel signupViewModel;
    private LoginViewModel loginViewModel;
    private LoggedInViewModel loggedInViewModel;
    private LoggedInView loggedInView;
    private LoginView loginView;
    private LoginController loginController;

    public AppBuilder() {
        this(Paths.get(System.getProperty("user.home"), ".musify"), Paths.get("users.csv"));
    }

    AppBuilder(Path storageDirectory, Path legacyAccounts) {
        this.storageDirectory = storageDirectory;
        userDataAccessObject = new FileUserDataAccessObject(
                storageDirectory.resolve("users.csv"), legacyAccounts, userFactory);
        cardPanel.setLayout(cardLayout);
    }

    public AppBuilder addSignupView() {
        signupViewModel = new SignupViewModel();
        signupView = new SignupView(signupViewModel);
        cardPanel.add(signupView, SignupViewModel.VIEW_NAME);
        return this;
    }

    public AppBuilder addLoginView() {
        loginViewModel = new LoginViewModel();
        loginView = new LoginView(loginViewModel, () -> {
            viewManagerModel.setState(SignupViewModel.VIEW_NAME);
            viewManagerModel.notifyViewChanged();
        });
        cardPanel.add(loginView, LoginViewModel.VIEW_NAME);
        return this;
    }

    public AppBuilder addLoggedInView() {
        loggedInViewModel = new LoggedInViewModel();
        loggedInView = new LoggedInView(loggedInViewModel);
        cardPanel.add(loggedInView, LoggedInViewModel.VIEW_NAME);
        return this;
    }

    public AppBuilder addPlaylistUseCases() {
        final PlaylistViewModel playlistViewModel = new PlaylistViewModel();
        final PlaylistPresenter playlistPresenter = new PlaylistPresenter(playlistViewModel);
        final FilePlaylistDataAccessObject playlistDataAccessObject =
                new FilePlaylistDataAccessObject(storageDirectory.resolve("playlists"));
        final PlaylistInteractor playlistInteractor = new PlaylistInteractor(
                playlistDataAccessObject, playlistPresenter);
        final PlaylistController playlistController = new PlaylistController(playlistInteractor);

        final ShufflePresenter shufflePresenter = new ShufflePresenter(playlistPresenter);
        final ShuffleInteractor shuffleInteractor = new ShuffleInteractor(
                playlistDataAccessObject, shufflePresenter);
        final ShuffleController shuffleController = new ShuffleController(shuffleInteractor);

        final MusicBrainzClient musicClient = new MusicBrainzClient();
        final SearchViewModel searchViewModel = new SearchViewModel();
        final SearchPresenter searchPresenter = new SearchPresenter(
                searchViewModel, SwingUtilities::invokeLater);
        final SearchInteractor searchInteractor = new SearchInteractor(
                new MusicBrainzSearchDataAccessObject(musicClient), searchPresenter);
        final SearchController searchController = new SearchController(searchInteractor);

        final AlbumViewModel albumViewModel = new AlbumViewModel();
        final AlbumPresenter albumPresenter = new AlbumPresenter(
                albumViewModel, SwingUtilities::invokeLater);
        final MusicBrainzAlbumDataAccessObject albumData =
                new MusicBrainzAlbumDataAccessObject(musicClient);
        final AlbumController albumController = new AlbumController(
                new AlbumSearchInteractor(albumData, albumPresenter),
                new AlbumTracksInteractor(
                        new CachingAlbumTracksDataAccessObject(albumData), albumPresenter));

        loggedInView.setPlaylistView(new PlaylistView(playlistController, shuffleController,
                playlistViewModel, SampleSongs.all(), searchController, searchViewModel,
                albumController, albumViewModel));
        return this;
    }

    public AppBuilder addSignupUseCase() {
        final SignupOutputBoundary signupOutputBoundary = new SignupPresenter(viewManagerModel,
                signupViewModel, loginViewModel);
        final SignupInputBoundary userSignupInteractor = new SignupInteractor(
                userDataAccessObject, signupOutputBoundary, userFactory);

        SignupController controller = new SignupController(userSignupInteractor);
        signupView.setSignupController(controller);
        return this;
    }

    public AppBuilder addLoginUseCase() {
        final LoginOutputBoundary loginOutputBoundary = new LoginPresenter(viewManagerModel,
                loggedInViewModel, loginViewModel);
        final LoginInputBoundary loginInteractor = new LoginInteractor(
                userDataAccessObject, loginOutputBoundary);

        loginController = new LoginController(loginInteractor);
        loginView.setLoginController(loginController);
        return this;
    }

    public AppBuilder addChangePasswordUseCase() {
        final ChangePasswordOutputBoundary changePasswordOutputBoundary = new ChangePasswordPresenter(loggedInViewModel);

        final ChangePasswordInputBoundary changePasswordInteractor =
                new ChangePasswordInteractor(userDataAccessObject, changePasswordOutputBoundary, userFactory);

        ChangePasswordController changePasswordController = new ChangePasswordController(changePasswordInteractor);
        loggedInView.setChangePasswordController(changePasswordController);
        return this;
    }

    /**
     * Adds the Logout Use Case to the application.
     * @return this builder
     */
    public AppBuilder addLogoutUseCase() {
        final LogoutOutputBoundary logoutOutputBoundary = new LogoutPresenter(viewManagerModel,
                loggedInViewModel, loginViewModel);

        final LogoutInputBoundary logoutInteractor =
                new LogoutInteractor(userDataAccessObject, logoutOutputBoundary);

        final LogoutController logoutController = new LogoutController(logoutInteractor);
        loggedInView.setLogoutController(logoutController);
        return this;
    }

    public JFrame build() {
        final JFrame application = new JFrame("Musify");
        application.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);

        application.add(cardPanel);
        application.setMinimumSize(new Dimension(580, 510));

        viewManagerModel.setState(LoginViewModel.VIEW_NAME);
        viewManagerModel.notifyViewChanged();
        if (loginController != null) {
            loginController.resumeSession();
        }

        return application;
    }

}
