package view;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLConnection;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;

final class CoverArtwork {
    private final Map<URI, BufferedImage> images = new HashMap<>();
    private final Runnable repaint;

    CoverArtwork(Runnable repaint) {
        this.repaint = repaint;
    }

    Icon icon(URI artwork, int size) {
        if (artwork != null && "https".equalsIgnoreCase(artwork.getScheme()) && !images.containsKey(artwork)) {
            load(artwork);
        }
        final BufferedImage image = images.get(artwork);
        return new Icon() {
            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }

            @Override
            public void paintIcon(Component component, Graphics graphics, int x, int y) {
                final Graphics2D cover = (Graphics2D) graphics.create();
                cover.translate(x, y);
                cover.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                cover.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                final java.awt.TexturePaint artworkPaint = image == null ? null
                        : new java.awt.TexturePaint(image, new Rectangle(0, 0, size, size));
                cover.setPaint(artworkPaint == null ? LibraryStyle.SELECTED : artworkPaint);
                cover.fill(new RoundRectangle2D.Double(0, 0, size, size, 10, 10));
                if (image == null) {
                    cover.setColor(LibraryStyle.MUTED);
                    final int center = size / 2;
                    cover.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    cover.drawLine(center + 2, center + 4, center + 2, center - 7);
                    cover.drawLine(center + 2, center - 7, center + 7, center - 4);
                    cover.fillOval(center - 5, center + 1, 8, 6);
                }
                cover.dispose();
            }
        };
    }

    private void load(URI artwork) {
        images.put(artwork, null);
        new SwingWorker<BufferedImage, Void>() {
            @Override
            protected BufferedImage doInBackground() throws IOException {
                final URLConnection connection = artwork.toURL().openConnection();
                connection.setConnectTimeout(4000);
                connection.setReadTimeout(4000);
                try (InputStream stream = connection.getInputStream()) {
                    return ImageIO.read(stream);
                }
            }

            @Override
            protected void done() {
                try {
                    images.put(artwork, get());
                }
                catch (ExecutionException ignored) {
                    images.put(artwork, null);
                }
                catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
                repaint.run();
            }
        }.execute();
    }
}
