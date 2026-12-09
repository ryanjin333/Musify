package view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

final class YouTubeMusicSearch {
  private YouTubeMusicSearch() {
  }

  static JButton button(Component parent, Supplier<String> query) {
    final JButton button = LibraryStyle.button("Search YouTube Music", LibraryStyle.SELECTED,
        LibraryStyle.TEXT);
    button.setVisible(false);
    button.addActionListener(event -> {
      final String text = query.get().trim();
      if (text.isEmpty()) {
        return;
      }
      try {
        Desktop.getDesktop().browse(searchUri(text));
      } catch (IOException | UnsupportedOperationException | SecurityException exception) {
        JOptionPane.showMessageDialog(parent, "Could not open YouTube Music in your browser.");
      }
    });
    return button;
  }

  static JPanel footer(Component status, JButton button) {
    final JPanel footer = new JPanel(new BorderLayout(0, 6));
    footer.setOpaque(false);
    footer.add(status, BorderLayout.CENTER);
    footer.add(button, BorderLayout.SOUTH);
    return footer;
  }

  static URI searchUri(String query) {
    return URI.create("https://music.youtube.com/search?q="
        + URLEncoder.encode(query, StandardCharsets.UTF_8));
  }
}
