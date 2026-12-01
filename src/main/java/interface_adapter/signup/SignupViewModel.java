package interface_adapter.signup;

import java.util.ArrayList;
import java.util.List;

/**
 * The ViewModel for the Signup View.
 */
public class SignupViewModel {

    private final List<SignupViewModelListener> listeners = new ArrayList<>();

    public static final String VIEW_NAME = "sign up";

    private String error;

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public void addListener(SignupViewModelListener listener) {
        listeners.add(listener);
    }

    public void notifyStateChanged() {
        for (SignupViewModelListener listener : listeners) {
            listener.stateChanged();
        }
    }
}
