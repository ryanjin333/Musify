package view;

import java.awt.*;
import javax.swing.*;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicMenuItemUI;
import javax.swing.plaf.basic.BasicPopupMenuUI;

public final class LibraryStyle {
  static final Color CANVAS = new Color(0x141414);
  static final Color SURFACE = new Color(0x202020);
  static final Color TEXT = new Color(0xF2F2F2);
  static final Color MUTED = new Color(0xB5B5B5);
  static final Color LINE = new Color(0x3E3E3E);
  static final Color SIDEBAR = new Color(0x242424);
  static final Color SIDEBAR_TEXT = new Color(0xF5F5F5);
  static final Color SELECTED = new Color(0x444444);
  static final int POPUP_GAP = 8;
  private static final Color POPUP_SURFACE = new Color(0x303030);
  private static final Color PRESSED = new Color(0x353535);
  private static final int CORNER_ARC = 16;

  private LibraryStyle() {
  }

  public static void installDarkTheme() {
    for (String key : new String[]{"Panel.background", "OptionPane.background",
        "Viewport.background",
        "ScrollPane.background", "PopupMenu.background", "MenuItem.background"}) {
      UIManager.put(key, SURFACE);
    }
    for (String key : new String[]{"Label.foreground", "OptionPane.messageForeground",
        "MenuItem.foreground", "Button.foreground"}) {
      UIManager.put(key, TEXT);
    }
    UIManager.put("Button.background", SELECTED);
    UIManager.put("ButtonUI", DarkButtonUI.class.getName());
    UIManager.put("Button.border", BorderFactory.createEmptyBorder(8, 12, 8, 12));
    UIManager.put("Button.disabledText", MUTED);
    UIManager.put("MenuItem.selectionForeground", TEXT);
    UIManager.put("PopupMenu.border", BorderFactory.createLineBorder(LINE, 1, true));
    for (String field : new String[]{"TextField", "PasswordField"}) {
      UIManager.put(field + ".background", CANVAS);
      UIManager.put(field + ".foreground", TEXT);
      UIManager.put(field + ".caretForeground", TEXT);
      UIManager.put(field + ".selectionBackground", SELECTED);
      UIManager.put(field + ".selectionForeground", TEXT);
    }
  }

  static JLabel label(String text, int size, int style, Color color) {
    final JLabel label = new JLabel(text);
    label.putClientProperty("html.disable", true);
    label.setFont(label.getFont().deriveFont(style, (float) size));
    label.setForeground(color);
    return label;
  }

  static JTextField searchField(String accessibleName) {
    final JTextField field = new JTextField() {
      @Override
      protected void paintComponent(Graphics graphics) {
        fillRounded(graphics, getWidth(), getHeight(), getBackground());
        super.paintComponent(graphics);
      }
    };
    field.setOpaque(false);
    field.setPreferredSize(new Dimension(0, 30));
    field.setFont(field.getFont().deriveFont(13f));
    field.setBackground(CANVAS);
    field.setForeground(TEXT);
    field.setCaretColor(TEXT);
    field.setSelectionColor(MUTED);
    field.setSelectedTextColor(CANVAS);
    field.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
    field.getAccessibleContext().setAccessibleName(accessibleName);
    return field;
  }

  static String artistAndYear(String artist, String releaseDate) {
    final int separator = releaseDate.indexOf('-');
    final String year = separator < 0 ? releaseDate : releaseDate.substring(0, separator);
    return year.matches("[0-9]{4}") ? artist + " · " + year : artist;
  }

  static JPanel panel(LayoutManager layout, Color fill) {
    final JPanel panel = new JPanel(layout) {
      @Override
      protected void paintComponent(Graphics graphics) {
        fillRounded(graphics, getWidth(), getHeight(), getBackground());
        super.paintComponent(graphics);
      }
    };
    panel.setOpaque(false);
    panel.setBackground(fill);
    return panel;
  }

  static JButton button(String text, Color fill, Color color) {
    final JButton button = new JButton(text);
    button.setFont(button.getFont().deriveFont(Font.BOLD, 13f));
    button.setForeground(color);
    button.setBackground(fill);
    return button;
  }

  static JPopupMenu popupMenu() {
    final JPopupMenu menu = new JPopupMenu() {
      @Override
      protected void paintComponent(Graphics graphics) {
        fillRounded(graphics, getWidth(), getHeight(), POPUP_SURFACE, 24);
      }
    };
    menu.setUI(new BasicPopupMenuUI() {
      @Override
      public Popup getPopup(JPopupMenu popup, int x, int y) {
        final JLayeredPane layer = SwingUtilities.getRootPane(popup.getInvoker()).getLayeredPane();
        final Point location = new Point(x, y);
        SwingUtilities.convertPointFromScreen(location, layer);
        final Dimension size = popup.getPreferredSize();
        final JPanel container = new JPanel(new BorderLayout());
        container.setOpaque(false);
        container.add(popup, BorderLayout.CENTER);
        container.setBounds(
            Math.max(0, Math.min(location.x, layer.getWidth() - size.width)),
            Math.max(0, Math.min(location.y, layer.getHeight() - size.height)),
            size.width, size.height);
        return new Popup() {
          @Override
          public void show() {
            layer.add(container, JLayeredPane.POPUP_LAYER, 0);
            container.doLayout();
            popup.doLayout();
            layer.repaint(container.getBounds());
          }

          @Override
          public void hide() {
            final Rectangle bounds = container.getBounds();
            layer.remove(container);
            container.remove(popup);
            layer.repaint(bounds);
          }
        };
      }
    });
    menu.setOpaque(false);
    menu.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
    return menu;
  }

  static JMenuItem menuItem(String text) {
    final JMenuItem item = new JMenuItem(text);
    item.setUI(new BasicMenuItemUI() {
      @Override
      protected void paintBackground(Graphics graphics, JMenuItem menuItem, Color background) {
        if (menuItem.isArmed() && menuItem.getMousePosition() == null) {
          fillRounded(graphics, menuItem.getWidth(), menuItem.getHeight(), SELECTED);
        }
      }
    });
    item.setOpaque(false);
    item.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 12));
    item.setFont(item.getFont().deriveFont(Font.PLAIN, 13f));
    return item;
  }

  public static final class DarkButtonUI extends BasicButtonUI {
    public static ComponentUI createUI(JComponent component) {
      return new DarkButtonUI();
    }

    @Override
    protected void installDefaults(AbstractButton button) {
      super.installDefaults(button);
      LookAndFeel.installProperty(button, "opaque", false);
      LookAndFeel.installProperty(button, "rolloverEnabled", false);
    }

    @Override
    public void paint(Graphics graphics, JComponent component) {
      final AbstractButton button = (AbstractButton) component;
      if (button.isContentAreaFilled()) {
        final ButtonModel model = button.getModel();
        final boolean pressed = button.isEnabled() && model.isPressed() && model.isArmed();
        final Color fill = pressed ? PRESSED : button.getBackground();
        fillRounded(graphics, button.getWidth(), button.getHeight(), fill);
      }
      super.paint(graphics, component);
    }

    @Override
    protected void paintText(Graphics graphics, AbstractButton button, Rectangle textBounds,
        String text) {
      if (button.isEnabled()) {
        super.paintText(graphics, button, textBounds, text);
      } else {
        graphics.setColor(MUTED);
        graphics.drawString(text, textBounds.x,
            textBounds.y + graphics.getFontMetrics().getAscent());
      }
    }

    @Override
    protected void paintFocus(Graphics graphics, AbstractButton button,
                  Rectangle view, Rectangle text, Rectangle icon) {
      final Graphics2D outline = (Graphics2D) graphics.create();
      outline.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      outline.setColor(MUTED);
      outline.drawRoundRect(1, 1, button.getWidth() - 3, button.getHeight() - 3, CORNER_ARC,
          CORNER_ARC);
      outline.dispose();
    }
  }

  static void fillRounded(Graphics graphics, int width, int height, Color fill) {
    fillRounded(graphics, width, height, fill, CORNER_ARC);
  }

  private static void fillRounded(Graphics graphics, int width, int height, Color fill, int arc) {
    final Graphics2D rounded = (Graphics2D) graphics.create();
    rounded.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    rounded.setColor(fill);
    rounded.fillRoundRect(0, 0, width, height, arc, arc);
    rounded.dispose();
  }

  static class ListRow extends DefaultListCellRenderer {
    ListRow() {
      putClientProperty("html.disable", true);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      final Graphics2D highlight = (Graphics2D) graphics.create();
      highlight.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
          RenderingHints.VALUE_ANTIALIAS_ON);
      highlight.setColor(getBackground());
      highlight.fillRoundRect(2, 3, getWidth() - 4, getHeight() - 6, 12, 12);
      highlight.dispose();
      super.paintComponent(graphics);
    }

    @Override
    public boolean isOpaque() {
      return false;
    }
  }
}
