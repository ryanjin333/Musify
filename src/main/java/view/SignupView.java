package view;

import interface_adapter.signup.SignupController;
import interface_adapter.signup.SignupViewModel;
import interface_adapter.signup.SignupViewModelListener;

import javax.swing.*;
import java.awt.*;

public class SignupView extends JPanel implements SignupViewModelListener {
    private final SignupViewModel signupViewModel;
    private final AuthForm form = new AuthForm("Create an account");
    private final JTextField username = new JTextField();
    private final JPasswordField password = new JPasswordField();
    private final JPasswordField repeatPassword = new JPasswordField();
    private SignupController signupController;

    public SignupView(SignupViewModel signupViewModel) {
        super(new BorderLayout());
        this.signupViewModel = signupViewModel;
        signupViewModel.addListener(this);

        form.addField("Username", username);
        form.addField("Password", password);
        form.addField("Confirm password", repeatPassword);
        form.addActions("Create account", this::submit, "Back to sign in", () -> {
            clearPasswords();
            form.showError(null);
            signupController.switchToLoginView();
        });
        form.focusOnShow(username);
        username.addActionListener(event -> password.requestFocusInWindow());
        password.addActionListener(event -> repeatPassword.requestFocusInWindow());
        repeatPassword.addActionListener(event -> submit());
        add(form);
    }

    private void submit() {
        signupController.execute(username.getText(), AuthForm.readPassword(password),
                AuthForm.readPassword(repeatPassword));
    }

    @Override
    public void stateChanged() {
        final String error = signupViewModel.getError();
        if (error == null) {
            username.setText("");
            clearPasswords();
        }
        form.showError(error);
    }

    private void clearPasswords() {
        password.setText("");
        repeatPassword.setText("");
    }

    public void setSignupController(SignupController controller) {
        this.signupController = controller;
    }
}
