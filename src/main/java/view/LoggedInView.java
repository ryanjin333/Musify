package view;

import interface_adapter.logged_in.ChangePasswordController;
import interface_adapter.logged_in.LoggedInState;
import interface_adapter.logged_in.LoggedInViewModel;
import interface_adapter.logged_in.LoggedInViewModelListener;
import interface_adapter.logout.LogoutController;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;

import static view.LibraryStyle.*;

/**
 * The View for when the user is logged into the program.
 */
public class LoggedInView extends JPanel implements LoggedInViewModelListener {
    private final LoggedInViewModel loggedInViewModel;
    private final JButton account = button("", SELECTED, SIDEBAR_TEXT);
    private final JLabel accountName = label("", 13, Font.PLAIN, SIDEBAR_TEXT);
    private ChangePasswordController changePasswordController;
    private LogoutController logoutController;
    private PlaylistView playlistView;

    public LoggedInView(LoggedInViewModel loggedInViewModel) {
        super(new BorderLayout());
        this.loggedInViewModel = loggedInViewModel;
        this.loggedInViewModel.addListener(this);

        account.setLayout(new BorderLayout(8, 0));
        account.setPreferredSize(new Dimension(0, 36));
        account.setFocusPainted(false);
        account.add(accountName, BorderLayout.CENTER);
        account.add(label("⋯", 15, Font.PLAIN, SIDEBAR_TEXT), BorderLayout.EAST);
        final JPopupMenu options = popupMenu();
        final JMenuItem settings = menuItem("Settings");
        settings.addActionListener(event -> changePassword());
        final JMenuItem signOut = menuItem("Sign out");
        signOut.addActionListener(event -> logoutController.execute());
        options.add(settings);
        options.add(signOut);
        final PopupToggle accountOptions = new PopupToggle(account, options);
        account.addActionListener(event -> {
            final int menuHeight = options.getPreferredSize().height;
            options.setPopupSize(account.getWidth(), menuHeight);
            accountOptions.toggle(new Rectangle(0, 0, account.getWidth(), account.getHeight()),
                    0, -menuHeight - POPUP_GAP);
        });
    }

    public void setChangePasswordController(ChangePasswordController changePasswordController) {
        this.changePasswordController = changePasswordController;
    }

    public void setPlaylistView(PlaylistView playlistView) {
        this.playlistView = playlistView;
        this.playlistView.setAccountControl(account);
        this.add(playlistView, BorderLayout.CENTER);
    }

    public void setLogoutController(LogoutController logoutController) {
        this.logoutController = logoutController;
    }

    @Override
    public void stateChanged() {
        final String username = loggedInViewModel.getState().getUsername();
        accountName.setText(username);
        account.getAccessibleContext().setAccessibleName(username + " account options");
        if (playlistView != null) {
            if (username.isEmpty()) {
                playlistView.clearSession();
            }
            else {
                playlistView.loadPlaylists(username);
            }
        }
    }

    private void changePassword() {
        final JPasswordField passwordField = new JPasswordField(18);
        final JPanel settings = new JPanel(new BorderLayout(0, 8));
        settings.add(new JLabel("New password"), BorderLayout.NORTH);
        settings.add(passwordField, BorderLayout.CENTER);
        final int answer = JOptionPane.showConfirmDialog(this, settings, "Settings",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer == JOptionPane.OK_OPTION) {
            final char[] password = passwordField.getPassword();
            passwordField.setText("");
            try {
                changePasswordController.execute(loggedInViewModel.getState().getUsername(), new String(password));
            }
            finally {
                Arrays.fill(password, '\0');
            }
        }
    }

    /**
     * A password change attempt occurred.
     */
    @Override
    public void passwordChanged() {
        final LoggedInState state = loggedInViewModel.getState();
        if (state.getPasswordError() == null) {
            JOptionPane.showMessageDialog(this, "Password updated for " + state.getUsername() + ".");
        }
        else {
            JOptionPane.showMessageDialog(this, state.getPasswordError());
        }
    }

    @Override
    public void signOutFailed(String error) {
        JOptionPane.showMessageDialog(this, error);
    }
}
