package view;

import javax.swing.*;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

final class PopupToggle {
    private final JComponent trigger;
    private final JPopupMenu menu;
    private Rectangle anchor;
    private long pressTime = -1;
    private long dismissalTime = -1;

    PopupToggle(JComponent trigger, JPopupMenu menu) {
        this.trigger = trigger;
        this.menu = menu;
        trigger.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                pressTime = event.getWhen();
            }
        });
        menu.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent event) {
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent event) {
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent event) {
                final AWTEvent cause = EventQueue.getCurrentEvent();
                if (cause instanceof MouseEvent && cause.getID() == MouseEvent.MOUSE_PRESSED && anchor != null) {
                    final MouseEvent click = (MouseEvent) cause;
                    final Point point = click.getLocationOnScreen();
                    SwingUtilities.convertPointFromScreen(point, trigger);
                    if (anchor.contains(point)) {
                        dismissalTime = click.getWhen();
                    }
                }
            }
        });
    }

    void toggle(Rectangle target, int x, int y) {
        final AWTEvent event = EventQueue.getCurrentEvent();
        final boolean justDismissed = event instanceof MouseEvent && dismissalTime == pressTime
                && pressTime != -1 && target.equals(anchor);
        dismissalTime = -1;

        if (justDismissed) {
            return;
        }
        if (menu.isVisible()) {
            menu.setVisible(false);
            if (target.equals(anchor)) {
                return;
            }
        }
        anchor = target;
        menu.show(trigger, x, y);
    }
}
