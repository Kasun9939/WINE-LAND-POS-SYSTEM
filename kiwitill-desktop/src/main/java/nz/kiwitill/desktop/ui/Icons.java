package nz.kiwitill.desktop.ui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Simple two-tone icons drawn in code (no image files to ship).
 * Each icon is drawn on a 48 x 48 grid and scaled to the size asked for.
 */
public final class Icons {

    private Icons() {
    }

    public static Icon of(String kind, int size) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g0, int x, int y) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.translate(x, y);
                g.scale(size / 48.0, size / 48.0);
                draw(kind, g);
                g.dispose();
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    private static void draw(String kind, Graphics2D g) {
        Color main = Theme.TEAL, accent = Theme.WARN, ink = Theme.INK;
        g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (kind) {
            case "till" -> {
                // cash register: screen on a post, body with keys, drawer
                g.setColor(ink);
                g.fill(new RoundRectangle2D.Double(26, 6, 16, 11, 3, 3));
                g.setColor(accent);
                g.fill(new RoundRectangle2D.Double(28, 8, 12, 7, 2, 2));
                g.setColor(ink);
                g.fillRect(32, 16, 4, 6);
                g.setColor(main);
                g.fill(new RoundRectangle2D.Double(5, 21, 38, 15, 5, 5));
                g.setColor(Color.WHITE);
                for (int r = 0; r < 2; r++) for (int k = 0; k < 5; k++) g.fillRect(9 + k * 6, 24 + r * 6, 4, 3);
                g.setColor(Theme.TEAL_DARK);
                g.fill(new RoundRectangle2D.Double(3, 36, 42, 8, 3, 3));
                g.setColor(accent);
                g.fillRect(20, 39, 8, 2);
            }
            case "calendar" -> {
                g.setColor(Color.WHITE);
                g.fill(new RoundRectangle2D.Double(6, 9, 36, 33, 5, 5));
                g.setColor(main);
                g.fill(new RoundRectangle2D.Double(6, 9, 36, 10, 5, 5));
                g.fillRect(6, 14, 36, 5);
                g.setColor(ink);
                g.draw(new RoundRectangle2D.Double(6, 9, 36, 33, 5, 5));
                g.drawLine(15, 5, 15, 13);
                g.drawLine(33, 5, 33, 13);
                g.setColor(Theme.MUTED);
                for (int r = 0; r < 3; r++) for (int k = 0; k < 4; k++) g.fillRect(11 + k * 8, 23 + r * 6, 4, 3);
                g.setColor(accent);
                g.fill(new Ellipse2D.Double(26, 33, 9, 7));
            }
            case "boxes" -> {
                box(g, 4, 22, 20, main, accent);
                box(g, 24, 22, 20, Theme.TEAL_DARK, accent);
                box(g, 14, 4, 20, main, accent);
            }
            case "chart" -> {
                g.setColor(ink);
                g.drawLine(6, 42, 44, 42);
                g.drawLine(6, 42, 6, 6);
                g.setColor(main);
                g.fillRect(11, 28, 7, 13);
                g.fillRect(21, 20, 7, 21);
                g.fillRect(31, 12, 7, 29);
                g.setColor(accent);
                Path2D p = new Path2D.Double();
                p.moveTo(10, 24); p.lineTo(22, 15); p.lineTo(30, 18); p.lineTo(42, 6);
                g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(p);
            }
            case "people" -> {
                g.setColor(Theme.TEAL_DARK);
                g.fill(new Ellipse2D.Double(27, 9, 12, 12));
                g.fill(new Arc2D.Double(21, 23, 24, 24, 0, 180, Arc2D.CHORD));
                g.setColor(main);
                g.fill(new Ellipse2D.Double(10, 12, 14, 14));
                g.fill(new Arc2D.Double(3, 29, 28, 26, 0, 180, Arc2D.CHORD));
                g.setColor(accent);
                g.fill(new Ellipse2D.Double(33, 30, 10, 10));
            }
            case "gear" -> {
                g.setColor(main);
                g.translate(24, 24);
                for (int k = 0; k < 8; k++) {
                    g.fill(new RoundRectangle2D.Double(-4, -21, 8, 10, 2, 2));
                    g.rotate(Math.PI / 4);
                }
                g.fill(new Ellipse2D.Double(-15, -15, 30, 30));
                g.setColor(accent);
                g.fill(new Ellipse2D.Double(-7, -7, 14, 14));
                g.setColor(ink);
                g.fill(new Ellipse2D.Double(-3, -3, 6, 6));
            }
            case "lock" -> {
                g.setColor(ink);
                g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Arc2D.Double(14, 5, 20, 22, 0, 180, Arc2D.OPEN));
                g.drawLine(14, 16, 14, 22);
                g.drawLine(34, 16, 34, 22);
                g.setColor(accent);
                g.fill(new RoundRectangle2D.Double(8, 21, 32, 23, 6, 6));
                g.setColor(ink);
                g.fill(new Ellipse2D.Double(21, 27, 6, 6));
                g.fillRect(23, 31, 2, 7);
            }
            case "exit" -> {
                g.setColor(Theme.TEAL_DARK);
                g.fill(new RoundRectangle2D.Double(8, 5, 22, 39, 3, 3));
                g.setColor(Theme.WARN_SOFT);
                g.fillRect(12, 9, 14, 31);
                g.setColor(ink);
                g.fill(new Ellipse2D.Double(21, 23, 3, 3));
                g.setColor(Theme.BAD);
                g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(26, 25, 44, 25);
                g.drawLine(37, 18, 44, 25);
                g.drawLine(37, 32, 44, 25);
            }
            case "logo" -> {
                // receipt slip with a fern-like K mark: the Wine Land logo
                Path2D slip = new Path2D.Double();
                slip.moveTo(8, 3); slip.lineTo(40, 3); slip.lineTo(40, 42);
                for (int k = 0; k < 4; k++) { slip.lineTo(36 - k * 8, 46); slip.lineTo(32 - k * 8, 42); }
                slip.lineTo(8, 46); slip.closePath();
                g.setColor(Color.WHITE);
                g.fill(slip);
                g.setColor(main);
                g.draw(slip);
                g.setColor(main);
                g.setFont(new Font(Theme.SANS, Font.BOLD, 26));
                g.drawString("K", 14, 30);
                g.setColor(accent);
                g.fillRect(13, 35, 22, 3);
            }
            default -> {
                g.setColor(main);
                g.fill(new Ellipse2D.Double(8, 8, 32, 32));
            }
        }
    }

    private static void box(Graphics2D g, int x, int y, int s, Color body, Color tape) {
        g.setColor(body);
        g.fill(new RoundRectangle2D.Double(x, y, s, s, 3, 3));
        g.setColor(tape);
        g.fillRect(x + s / 2 - 2, y, 4, s);
        g.setColor(Theme.INK);
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new RoundRectangle2D.Double(x, y, s, s, 3, 3));
    }
}
