package view;

import interface_adapter.login.LoginController;
import interface_adapter.login.LoginState;
import interface_adapter.login.LoginViewModel;
import interface_adapter.login.LoginViewModelListener;

import javax.swing.*;
import java.awt.*;

public class LoginView extends JPanel implements LoginViewModelListener {
    private final LoginViewModel loginViewModel;
    private final AuthForm form = new AuthForm("Sign in");
    private final JTextField username = new JTextField();
    private final JPasswordField password = new JPasswordField();
    private LoginController loginController;

    public LoginView(LoginViewModel loginViewModel, Runnable showSignup) {
        super(new BorderLayout());
        this.loginViewModel = loginViewModel;
        loginViewModel.addListener(this);

        form.addField("Username", username);
        form.addField("Password", password);
        form.addActions("Sign in", this::submit, "Create an account", () -> {
            password.setText("");
            form.showError(null);
            showSignup.run();
        });
        form.focusOnShow(username);
        username.addActionListener(event -> password.requestFocusInWindow());
        password.addActionListener(event -> submit());
        add(form);
    }

    private void submit() {
        final String enteredPassword = AuthForm.readPassword(password);
        password.setText("");
        loginController.execute(username.getText(), enteredPassword);
    }

    @Override
    public void stateChanged() {
        final LoginState state = loginViewModel.getState();
        if (state.getLoginError() == null) {
            username.setText(state.getUsername());
            password.setText("");
        }
        else {
            password.requestFocusInWindow();
        }
        form.showError(state.getLoginError());
    }

    public void setLoginController(LoginController loginController) {
        this.loginController = loginController;
    }
}
