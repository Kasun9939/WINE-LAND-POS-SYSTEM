package nz.kiwitill.desktop.ui;

import nz.kiwitill.desktop.AppContext;
import nz.kiwitill.desktop.backend.BackendException;
import nz.kiwitill.desktop.model.Models.CheckoutRequest;
import nz.kiwitill.desktop.model.Models.Quote;
import nz.kiwitill.desktop.model.Models.Receipt;
import nz.kiwitill.desktop.util.Money;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Takes payment for a sale. Cash: amount received and change (total rounded to 10c).
 * EFTPOS: sends the exact amount to the terminal (a mock terminal on the server / in demo mode).
 * On success the server saves the sale and returns the receipt.
 */
public class PaymentDialog extends JDialog {

    private final AppContext ctx;
    private final Quote quote;
    private final CheckoutRequest template;
    private final boolean cash;

    final JTextField tendered = new JTextField();
    private final JLabel change = new JLabel(" ");
    final JCheckBox decline = new JCheckBox("Simulate a declined card (testing)");
    private final JLabel terminal = new JLabel("Ready to send to the terminal", SwingConstants.CENTER);
    final JTextField buyerName = new JTextField();
    final JTextField buyerId = new JTextField();
    private final JLabel error = new JLabel(" ");
    final JButton go;
    private Receipt receipt;

    public PaymentDialog(JFrame owner, AppContext ctx, Quote quote, CheckoutRequest template) {
        super(owner, true);
        this.ctx = ctx;
        this.quote = quote;
        this.template = template;
        this.cash = "CASH".equals(template.paymentMethod());
        setTitle(cash ? "Cash payment" : "EFTPOS payment");
        go = Ui.button(cash ? "Complete sale" : "Send to terminal", Ui.Kind.PRIMARY);

        JPanel body = new JPanel(new GridBagLayout());
        body.setBackground(Color.WHITE);
        body.setBorder(BorderFactory.createEmptyBorder(16, 20, 10, 20));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1; c.insets = new Insets(4, 0, 4, 0);

        body.add(duePanel(), c);
        if (cash) {
            body.add(quickTender(), c);
            body.add(Ui.label("Cash received", Font.BOLD, 14), c);
            tendered.setFont(Theme.font(Font.BOLD, 26));
            tendered.setHorizontalAlignment(SwingConstants.RIGHT);
            tendered.setPreferredSize(new Dimension(300, 50));
            body.add(tendered, c);
            change.setFont(Theme.font(Font.BOLD, 24));
            change.setOpaque(true);
            change.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
            body.add(change, c);
            tendered.getDocument().addDocumentListener(new DocumentListener() {
                public void insertUpdate(DocumentEvent e) { updateChange(); }
                public void removeUpdate(DocumentEvent e) { updateChange(); }
                public void changedUpdate(DocumentEvent e) { updateChange(); }
            });
        } else {
            terminal.setFont(Theme.font(Font.BOLD, 16));
            terminal.setOpaque(true);
            terminal.setBackground(Theme.BG);
            terminal.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createDashedBorder(Theme.MUTED, 4, 4),
                    BorderFactory.createEmptyBorder(18, 10, 18, 10)));
            body.add(terminal, c);
            decline.setOpaque(false);
            body.add(decline, c);
        }
        if (quote.taxInvoice()) {
            boolean needed = quote.total().compareTo(Money.BUYER_DETAILS_THRESHOLD) > 0;
            c.insets = new Insets(12, 0, 2, 0);
            body.add(Ui.label("Tax invoice: buyer details " + (needed ? "(needed over $1,000)" : "(optional)"), Font.BOLD, 14), c);
            c.insets = new Insets(2, 0, 2, 0);
            body.add(Ui.muted("Buyer name"), c);
            body.add(buyerName, c);
            body.add(Ui.muted("Buyer identifier: address, phone, email, NZBN or GST number"), c);
            body.add(buyerId, c);
        }
        error.setForeground(Theme.BAD);
        error.setFont(Theme.font(Font.BOLD, 14));
        c.insets = new Insets(8, 0, 0, 0);
        body.add(error, c);

        JButton back = Ui.button("Back (Esc)", Ui.Kind.NORMAL);
        back.addActionListener(e -> dispose());
        go.addActionListener(e -> submit());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        buttons.setBackground(Color.WHITE);
        buttons.add(back);
        buttons.add(go);

        JPanel root = new JPanel(new BorderLayout());
        root.add(Ui.header(cash ? "Cash payment" : "EFTPOS payment", null), BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(go);
        Ui.bindKey(getRootPane(), "ESCAPE", this::dispose);
        if (cash) updateChange();
        pack();
        setSize(Math.max(getWidth(), 460), getHeight());
        setLocationRelativeTo(owner);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                if (cash) tendered.requestFocusInWindow();
                else go.requestFocusInWindow();
            }
        });
    }

    private JPanel duePanel() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(1, 0, 1, 0);
        int row = 0;
        row = line(p, c, row, "Total", Money.fmt(quote.total()), 15);
        if (cash && quote.rounding().signum() != 0) row = line(p, c, row, "Cash rounding", Money.signed(quote.rounding()), 15);
        JLabel due = Ui.value(Money.fmt(quote.amountDue()), 42);
        due.setForeground(Theme.TEAL);
        c.gridy = row; c.gridx = 0; c.weightx = 0; c.anchor = GridBagConstraints.SOUTHWEST;
        p.add(Ui.label("To pay", Font.BOLD, 18), c);
        c.gridx = 1; c.weightx = 1;
        p.add(due, c);
        return p;
    }

    private static int line(JPanel p, GridBagConstraints c, int row, String name, String value, int size) {
        c.gridy = row; c.gridx = 0; c.weightx = 0;
        p.add(Ui.label(name, Font.PLAIN, size), c);
        c.gridx = 1; c.weightx = 1;
        p.add(Ui.value(value, size), c);
        return row + 1;
    }

    /** Exact, then the next banknotes up. */
    private JPanel quickTender() {
        JPanel p = new JPanel(new GridLayout(1, 4, 8, 0));
        p.setOpaque(false);
        List<BigDecimal> amounts = new ArrayList<>();
        amounts.add(quote.amountDue());
        for (int note : new int[]{5, 10, 20, 50, 100}) {
            BigDecimal n = BigDecimal.valueOf(note);
            if (n.compareTo(quote.amountDue()) > 0 && amounts.size() < 4) amounts.add(n);
        }
        for (int i = 0; i < amounts.size(); i++) {
            BigDecimal a = amounts.get(i);
            JButton b = Ui.button(i == 0 ? "Exact" : "$" + a.toPlainString(), Ui.Kind.NORMAL);
            b.setPreferredSize(new Dimension(90, 44));
            b.addActionListener(e -> {
                tendered.setText(a.setScale(2).toPlainString());
                tendered.requestFocusInWindow();
            });
            p.add(b);
        }
        return p;
    }

    private void updateChange() {
        BigDecimal t = Money.parse(tendered.getText());
        boolean enough = t != null && t.compareTo(quote.amountDue()) >= 0;
        go.setEnabled(enough);
        if (t == null) {
            change.setText("Enter the cash received");
            change.setBackground(Color.WHITE);
            change.setForeground(Theme.MUTED);
        } else if (!enough) {
            change.setText("Still owing " + Money.fmt(quote.amountDue().subtract(t)));
            change.setBackground(Color.WHITE);
            change.setForeground(Theme.BAD);
        } else {
            change.setText("Change   " + Money.fmt(t.subtract(quote.amountDue())));
            change.setBackground(Theme.TEAL_SOFT);
            change.setForeground(Theme.INK);
        }
    }

    void submit() {
        if (!go.isEnabled()) return;
        go.setEnabled(false);
        error.setText(" ");
        CheckoutRequest req = new CheckoutRequest(template.lines(), template.memberId(), template.paymentMethod(),
                cash ? Money.parse(tendered.getText()) : null, template.ageVerified(), !cash && decline.isSelected(),
                blank(buyerName.getText()), blank(buyerId.getText()));
        if (cash) {
            finish(req);
        } else {
            terminal.setText("Customer to present card...");
            terminal.setBackground(Theme.WARN_SOFT);
            Timer t = new Timer(900, e -> finish(req));
            t.setRepeats(false);
            t.start();
        }
    }

    private void finish(CheckoutRequest req) {
        try {
            receipt = ctx.backend().checkout(req);
            dispose();
        } catch (BackendException e) {
            error.setText("<html>" + e.getMessage() + "</html>");
            if (!cash) {
                terminal.setText("Payment not completed. Try again or take cash.");
                terminal.setBackground(Theme.BG);
            }
            go.setEnabled(true);
            pack();
        }
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** The receipt if the sale went through, otherwise null. */
    public Receipt receipt() {
        return receipt;
    }
}
