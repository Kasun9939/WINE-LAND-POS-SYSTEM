package nz.kiwitill.desktop.ui;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

/**
 * Date of birth typed into three boxes:  [DD] / [MM] / [YYYY]
 * - only digits can be typed
 * - when a box is full, the cursor jumps to the next box
 * - Backspace in an empty box goes back to the previous one
 */
public class DateOfBirthField extends JPanel {

    private final JTextField day = box(2);
    private final JTextField month = box(2);
    private final JTextField year = box(4);

    public DateOfBirthField() {
        super(new FlowLayout(FlowLayout.LEFT, 6, 0));
        setOpaque(false);
        add(withCaption(day, "DD"));
        add(slash());
        add(withCaption(month, "MM"));
        add(slash());
        add(withCaption(year, "YYYY"));

        link(day, null, month);
        link(month, day, year);
        link(year, month, null);

        // put the cursor in the first empty box whenever the pop-up opens
        addAncestorListener(new AncestorListener() {
            public void ancestorAdded(AncestorEvent e) { SwingUtilities.invokeLater(() -> firstEmpty().requestFocusInWindow()); }
            public void ancestorRemoved(AncestorEvent e) { }
            public void ancestorMoved(AncestorEvent e) { }
        });
    }

    /** The date as dd/MM/yyyy (e.g. "09/06/2000"), or "" if a box is empty. */
    public String getText() {
        String d = day.getText(), m = month.getText(), y = year.getText();
        if (d.isEmpty() || m.isEmpty() || y.isEmpty()) return "";
        return pad(d) + "/" + pad(m) + "/" + y;
    }

    public void clear() {
        day.setText("");
        month.setText("");
        year.setText("");
    }

    // ------------------------------------------------------------------ helpers

    private static JTextField box(int digits) {
        JTextField f = new JTextField(digits);
        f.setFont(Theme.font(Font.BOLD, 26));
        f.setHorizontalAlignment(SwingConstants.CENTER);
        f.setPreferredSize(new Dimension(digits == 2 ? 70 : 112, 52));
        ((AbstractDocument) f.getDocument()).setDocumentFilter(new DigitsOnly(digits));
        f.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                f.selectAll();   // typing again replaces what's there
            }
        });
        return f;
    }

    /** Box with a small caption (DD, MM, YYYY) under it. */
    private static JPanel withCaption(JTextField f, String caption) {
        JPanel p = new JPanel(new BorderLayout(0, 2));
        p.setOpaque(false);
        p.add(f, BorderLayout.CENTER);
        JLabel c = Ui.muted(caption);
        c.setHorizontalAlignment(SwingConstants.CENTER);
        p.add(c, BorderLayout.SOUTH);
        return p;
    }

    private static JLabel slash() {
        JLabel s = Ui.label("/", Font.BOLD, 26);
        s.setForeground(Theme.MUTED);
        return s;
    }

    /** Jump forward when a box is full; Backspace in an empty box jumps back. */
    private static void link(JTextField f, JTextField prev, JTextField next) {
        int max = f.getColumns();   // 2 for DD and MM, 4 for YYYY
        f.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                if (next != null && f.getText().length() == max && f.isFocusOwner()) {
                    SwingUtilities.invokeLater(next::requestFocusInWindow);
                }
            }
            public void removeUpdate(DocumentEvent e) { }
            public void changedUpdate(DocumentEvent e) { }
        });
        f.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_BACK_SPACE && f.getText().isEmpty() && prev != null) {
                    prev.requestFocusInWindow();
                    e.consume();
                }
            }
        });
    }

    private JTextField firstEmpty() {
        if (day.getText().isEmpty()) return day;
        if (month.getText().isEmpty()) return month;
        return year;
    }

    private static String pad(String twoDigits) {
        return twoDigits.length() == 1 ? "0" + twoDigits : twoDigits;
    }

    /** Lets only digits in, and no more than max of them. */
    private static class DigitsOnly extends DocumentFilter {
        final int max;

        DigitsOnly(int max) {
            this.max = max;
        }

        @Override
        public void insertString(FilterBypass fb, int offset, String text, AttributeSet attr) throws BadLocationException {
            replace(fb, offset, 0, text, attr);
        }

        @Override
        public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs) throws BadLocationException {
            String digits = text == null ? "" : text.replaceAll("\\D", "");
            int room = max - (fb.getDocument().getLength() - length);
            if (digits.length() > room) digits = digits.substring(0, Math.max(0, room));
            super.replace(fb, offset, length, digits, attrs);
        }
    }
}

