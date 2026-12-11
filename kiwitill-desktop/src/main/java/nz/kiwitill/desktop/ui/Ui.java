package nz.kiwitill.desktop.ui;

import nz.kiwitill.desktop.backend.BackendException;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.util.function.Supplier;

/** Small helpers so every screen looks and behaves the same. */
public final class Ui {

    public enum Kind { PRIMARY, NORMAL, DANGER, WARN }

    private Ui() {
    }

    // ------------------------------------------------------------ backend calls

    /**
     * Runs a backend call with a wait cursor. If it fails, shows the message and returns null.
     * (Calls are quick on a local network; a bigger app would use SwingWorker for slow calls.)
     */
    public static <T> T call(Component parent, Supplier<T> work) {
        Window w = parent == null ? null : (parent instanceof Window win ? win : javax.swing.SwingUtilities.getWindowAncestor(parent));
        if (w != null) w.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            return work.get();
        } catch (BackendException e) {
            error(parent, e.getMessage());
            return null;
        } finally {
            if (w != null) w.setCursor(Cursor.getDefaultCursor());
        }
    }

    public static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Wine Land", JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Wine Land", JOptionPane.INFORMATION_MESSAGE);
    }

    // --------------------------------------------------------------- controls

    /** A flat, rounded button that keeps its colors under any look and feel. */
    public static JButton button(String text, Kind kind) {
        JButton b = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill = switch (kind) {
                    case PRIMARY -> Theme.TEAL;
                    case WARN -> Theme.WARN;
                    default -> Color.WHITE;
                };
                if (!isEnabled()) fill = new Color(0xE6E9EB);
                else if (getModel().isPressed()) fill = fill.darker();
                else if (getModel().isRollover() && kind == Kind.PRIMARY) fill = Theme.TEAL_DARK;
                g.setColor(fill);
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                Color edge = kind == Kind.DANGER ? Theme.BAD
                        : getModel().isRollover() && isEnabled() ? Theme.TEAL : kind == Kind.PRIMARY ? Theme.TEAL : Theme.RULE;
                g.setColor(edge);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g.dispose();
                super.paintComponent(g0);
            }
        };
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(true);
        b.setOpaque(false);
        b.setRolloverEnabled(true);
        b.setFont(Theme.font(Font.BOLD, 15));
        b.setForeground(switch (kind) {
            case PRIMARY -> Color.WHITE;
            case DANGER -> Theme.BAD;
            default -> Theme.INK;
        });
        b.setMargin(new Insets(8, 16, 8, 16));
        b.setPreferredSize(new Dimension(Math.max(110, b.getPreferredSize().width + 20), 42));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    public static JLabel label(String text, int style, int size) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.font(style, size));
        l.setForeground(Theme.INK);
        return l;
    }

    public static JLabel muted(String text) {
        JLabel l = label(text, Font.PLAIN, 13);
        l.setForeground(Theme.MUTED);
        return l;
    }

    public static JLabel value(String text, int size) {
        JLabel l = label(text, Font.BOLD, size);
        l.setHorizontalAlignment(SwingConstants.RIGHT);
        return l;
    }

    /** White card with a light border. */
    public static JPanel card(java.awt.LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setBackground(Theme.PANEL);
        p.setBorder(cardBorder());
        return p;
    }

    public static Border cardBorder() {
        return BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.RULE),
                BorderFactory.createEmptyBorder(12, 14, 12, 14));
    }

    /** The teal title bar at the top of each window. */
    public static JPanel header(String title, String subtitle) {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.TEAL);
        bar.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
        JLabel t = new JLabel(title);
        t.setFont(Theme.font(Font.BOLD, 22));
        t.setForeground(Color.WHITE);
        bar.add(t, BorderLayout.WEST);
        if (subtitle != null) {
            JLabel s = new JLabel(subtitle);
            s.setFont(Theme.font(Font.PLAIN, 14));
            s.setForeground(new Color(0xD7ECEC));
            bar.add(s, BorderLayout.EAST);
        }
        return bar;
    }

    /** One hint in the bottom bar: the key, what it does, and (optionally) the action a click runs. */
    public record KeyHint(String key, String label, Runnable action) {
    }

    /** A strip of function-key hints along the bottom of a window (not clickable). */
    public static JPanel keyHints(String... hints) {
        KeyHint[] list = new KeyHint[hints.length];
        for (int i = 0; i < hints.length; i++) {
            String[] parts = hints[i].split(" ", 2);
            list[i] = new KeyHint(parts[0], parts.length > 1 ? parts[1] : "", null);
        }
        return keyBar(list);
    }

    /** A strip of key hints along the bottom of a window. Hints with an action can also be clicked. */
    public static JPanel keyBar(KeyHint... hints) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 6));
        p.setBackground(Theme.INK);
        for (KeyHint h : hints) {
            JLabel key = new JLabel(h.key());
            key.setFont(Theme.font(Font.BOLD, 12));
            key.setForeground(Theme.INK);
            key.setOpaque(true);
            key.setBackground(Theme.WARN);
            key.setBorder(BorderFactory.createEmptyBorder(1, 6, 1, 6));
            JLabel what = new JLabel(h.label());
            what.setFont(Theme.font(Font.PLAIN, 12));
            what.setForeground(Color.WHITE);
            JPanel pair = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
            pair.setOpaque(false);
            pair.add(key);
            pair.add(what);
            if (h.action() != null) {
                pair.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                pair.setToolTipText("Click, or press " + h.key());
                pair.addMouseListener(new java.awt.event.MouseAdapter() {
                    @Override
                    public void mouseClicked(java.awt.event.MouseEvent e) {
                        h.action().run();
                    }

                    @Override
                    public void mouseEntered(java.awt.event.MouseEvent e) {
                        what.setForeground(Theme.WARN);
                    }

                    @Override
                    public void mouseExited(java.awt.event.MouseEvent e) {
                        what.setForeground(Color.WHITE);
                    }
                });
            }
            p.add(pair);
        }
        return p;
    }

    /** Make a key (e.g. "F4", "ESCAPE", "DELETE") run an action anywhere in the window. */
    public static void bindKey(JRootPane root, String keyStroke, Runnable action) {
        String name = "kt-" + keyStroke;
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(keyStroke), name);
        root.getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    /** Consistent table look: taller rows, bold header, right-aligned money columns. */
    public static void styleTable(JTable t, int... rightAlignedColumns) {
        t.setRowHeight(30);
        t.setFont(Theme.font(Font.PLAIN, 14));
        t.setShowVerticalLines(false);
        t.setGridColor(Theme.RULE);
        t.setFillsViewportHeight(true);
        t.setSelectionBackground(Theme.TEAL);
        t.setSelectionForeground(Color.WHITE);
        JTableHeader h = t.getTableHeader();
        h.setFont(Theme.font(Font.BOLD, 13));
        h.setReorderingAllowed(false);
        DefaultTableCellRenderer right = new DefaultTableCellRenderer();
        right.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int c : rightAlignedColumns) t.getColumnModel().getColumn(c).setCellRenderer(right);
    }
}