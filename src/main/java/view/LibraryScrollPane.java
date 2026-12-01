package view;

import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;

final class LibraryScrollPane extends JScrollPane {
    private static final int SCROLLBAR_WIDTH = 9;
    private static final int HIDE_DELAY_MS = 650;
    private boolean scrolling;
    private int lastPosition;

    LibraryScrollPane(JList<?> list) {
        super(list, VERTICAL_SCROLLBAR_AS_NEEDED, HORIZONTAL_SCROLLBAR_NEVER);
        setBorder(BorderFactory.createEmptyBorder());
        getViewport().setBackground(list.getBackground());

        final JScrollBar scrollbar = getVerticalScrollBar();
        scrollbar.setUI(new ScrollBarUI());
        scrollbar.setOpaque(false);
        scrollbar.setPreferredSize(new Dimension(SCROLLBAR_WIDTH, 0));
        final Timer hide = new Timer(HIDE_DELAY_MS, event -> {
            if (!scrollbar.getValueIsAdjusting()) {
                scrolling = false;
                scrollbar.repaint();
                ((Timer) event.getSource()).stop();
            }
        });
        final Runnable reveal = () -> {
            scrolling = true;
            scrollbar.repaint();
            hide.restart();
        };
        scrollbar.addAdjustmentListener(event -> {
            if (lastPosition != event.getValue() || event.getValueIsAdjusting()) {
                reveal.run();
            }
            lastPosition = event.getValue();
        });
        addMouseWheelListener(event -> {
            if (scrollbar.isVisible()) {
                reveal.run();
            }
        });
    }

    private final class ScrollBarUI extends BasicScrollBarUI {
        @Override
        protected void paintTrack(Graphics graphics, JComponent component, Rectangle bounds) {
        }

        @Override
        protected void paintThumb(Graphics graphics, JComponent component, Rectangle bounds) {
            if (scrolling && !bounds.isEmpty()) {
                final Graphics2D thumb = (Graphics2D) graphics.create();
                thumb.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                thumb.setColor(LibraryStyle.MUTED);
                thumb.fillRoundRect(bounds.x + 2, bounds.y + 2, bounds.width - 4, bounds.height - 4, 6, 6);
                thumb.dispose();
            }
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return hiddenArrow();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return hiddenArrow();
        }

        private JButton hiddenArrow() {
            final JButton button = new JButton();
            button.setPreferredSize(new Dimension(0, 0));
            return button;
        }
    }
}
