package view;

import javax.swing.*;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.HierarchyEvent;
import java.util.Arrays;

import static view.LibraryStyle.*;

/** Shared Swing layout and styling for the account forms. */
final class AuthForm extends JPanel {
    private static final Color ACCENT = new Color(0xA8E6CF);
    private static final Color ERROR = new Color(0xFFABA8);
    private static final int CONTENT_WIDTH = 320;

    private final JPanel card = panel(new GridBagLayout(), SURFACE);
    private final JLabel error = label(" ", 13, Font.PLAIN, ERROR);

    AuthForm(String title) {
        super(new GridBagLayout());
        setBackground(CANVAS);
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        card.setBorder(BorderFactory.createEmptyBorder(26, 32, 24, 32));
        add(card);
        addRow(label("Musify", 14, Font.BOLD, ACCENT), 8);
        addRow(label(title, 29, Font.BOLD, TEXT), 20);

        error.getAccessibleContext().setAccessibleName("Form error");
        // Keep the form width stable even when the account name in a message is long.
        error.setPreferredSize(new Dimension(CONTENT_WIDTH, error.getPreferredSize().height));
    }

    void addField(String caption, JTextField field) {
        final JLabel fieldLabel = label(caption, 13, Font.BOLD, TEXT);
        fieldLabel.setLabelFor(field);
        addRow(fieldLabel, 6);
        field.setFont(field.getFont().deriveFont(14f));
        field.setPreferredSize(new Dimension(CONTENT_WIDTH, 36));
        field.setBorder(fieldBorder(LINE));
        field.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent event) {
                field.setBorder(fieldBorder(ACCENT));
            }

            @Override
            public void focusLost(FocusEvent event) {
                field.setBorder(fieldBorder(LINE));
            }
        });
        addRow(field, 10);
    }

    void addActions(String primaryLabel, Runnable submit, String secondaryLabel, Runnable navigate) {
        final JButton primary = button(primaryLabel, ACCENT, CANVAS);
        primary.setPreferredSize(new Dimension(CONTENT_WIDTH, 38));
        primary.addActionListener(event -> submit.run());

        final JButton secondary = button(secondaryLabel, SURFACE, TEXT);
        secondary.addActionListener(event -> navigate.run());
        addRow(error, 8);
        addRow(primary, 6);
        addRow(secondary, 0);
    }

    void focusOnShow(JTextField field) {
        addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                SwingUtilities.invokeLater(field::requestFocusInWindow);
            }
        });
    }

    void showError(String message) {
        error.setText(message == null ? " " : message);
        error.setToolTipText(message);
        error.getAccessibleContext().setAccessibleDescription(message);
    }

    static String readPassword(JPasswordField field) {
        final char[] password = field.getPassword();
        try {
            return new String(password);
        }
        finally {
            Arrays.fill(password, '\0');
        }
    }

    private void addRow(JComponent component, int bottomGap) {
        final GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = card.getComponentCount();
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(0, 0, bottomGap, 0);
        card.add(component, constraints);
    }

    private static javax.swing.border.Border fieldBorder(Color color) {
        return BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(color, 1, true),
                BorderFactory.createEmptyBorder(4, 10, 4, 10));
    }
}
