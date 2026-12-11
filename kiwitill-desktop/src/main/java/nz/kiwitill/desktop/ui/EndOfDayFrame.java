package nz.kiwitill.desktop.ui;

import nz.kiwitill.desktop.AppContext;
import nz.kiwitill.desktop.model.Models.EndOfDay;
import nz.kiwitill.desktop.util.Money;
import nz.kiwitill.desktop.util.ReceiptFormatter;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/** End of day (Z report): sales summary and cashing up the till drawer. */
public class EndOfDayFrame extends JFrame {

    private final AppContext ctx;
    private final JTextField date = new JTextField(LocalDate.now().toString(), 10);
    private final JPanel kpis = new JPanel(new GridLayout(1, 5, 10, 0));
    private final JPanel takings = new JPanel(new GridBagLayout());
    private final JPanel drawer = new JPanel(new GridBagLayout());
    final JTextField counted = new JTextField(10);
    private final JLabel variance = new JLabel(" ");
    private EndOfDay eod;

    public EndOfDayFrame(AppContext ctx) {
        super("Wine Land - End of Day");
        this.ctx = ctx;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tools.setOpaque(false);
        tools.add(Ui.label("Trading day (yyyy-mm-dd)", Font.BOLD, 14));
        date.setFont(Theme.font(Font.PLAIN, 15));
        tools.add(date);
        JButton today = Ui.button("Today", Ui.Kind.NORMAL);
        JButton load = Ui.button("Load", Ui.Kind.NORMAL);
        JButton print = Ui.button("Print Z report", Ui.Kind.PRIMARY);
        tools.add(today);
        tools.add(load);
        tools.add(print);
        today.addActionListener(e -> { date.setText(LocalDate.now().toString()); load(); });
        load.addActionListener(e -> load());
        date.addActionListener(e -> load());
        print.addActionListener(e -> printReport());

        kpis.setOpaque(false);
        takings.setOpaque(false);
        drawer.setOpaque(false);
        JPanel t = Ui.card(new BorderLayout(0, 6));
        t.add(Ui.label("Takings", Font.BOLD, 17), BorderLayout.NORTH);
        JPanel tWrap = new JPanel(new BorderLayout());
        tWrap.setOpaque(false);
        tWrap.add(takings, BorderLayout.NORTH);
        t.add(tWrap, BorderLayout.CENTER);
        JPanel d = Ui.card(new BorderLayout(0, 6));
        d.add(Ui.label("Cash drawer", Font.BOLD, 17), BorderLayout.NORTH);
        JPanel dWrap = new JPanel(new BorderLayout());
        dWrap.setOpaque(false);
        dWrap.add(drawer, BorderLayout.NORTH);
        d.add(dWrap, BorderLayout.CENTER);
        JPanel count = new JPanel(new BorderLayout(8, 6));
        count.setOpaque(false);
        count.add(Ui.label("Cash counted in drawer", Font.BOLD, 14), BorderLayout.NORTH);
        counted.setFont(Theme.font(Font.BOLD, 22));
        counted.setHorizontalAlignment(SwingConstants.RIGHT);
        count.add(counted, BorderLayout.CENTER);
        variance.setFont(Theme.font(Font.BOLD, 16));
        count.add(variance, BorderLayout.SOUTH);
        d.add(count, BorderLayout.SOUTH);
        counted.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { showVariance(); }
            public void removeUpdate(DocumentEvent e) { showVariance(); }
            public void changedUpdate(DocumentEvent e) { showVariance(); }
        });

        JPanel two = new JPanel(new GridLayout(1, 2, 12, 0));
        two.setOpaque(false);
        two.add(t);
        two.add(d);

        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setBackground(Theme.BG);
        body.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel north = new JPanel(new BorderLayout(0, 12));
        north.setOpaque(false);
        north.add(tools, BorderLayout.NORTH);
        north.add(kpis, BorderLayout.CENTER);
        body.add(north, BorderLayout.NORTH);
        body.add(two, BorderLayout.CENTER);

        JPanel root = new JPanel(new BorderLayout());
        root.add(Ui.header("End of Day", "Sales summary and cash-up"), BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        root.add(Ui.keyHints("F5 Reload", "Esc Close"), BorderLayout.SOUTH);
        setContentPane(root);
        Ui.bindKey(getRootPane(), "F5", this::load);
        Ui.bindKey(getRootPane(), "ESCAPE", this::dispose);

        load();
        setSize(1100, 700);
        setLocationRelativeTo(null);
    }

    private void load() {
        LocalDate day;
        try {
            day = LocalDate.parse(date.getText().trim());
        } catch (DateTimeParseException e) {
            Ui.error(this, "Enter the date as yyyy-mm-dd, e.g. " + LocalDate.now());
            return;
        }
        EndOfDay e = Ui.call(this, () -> ctx.backend().endOfDay(day));
        if (e == null) return;
        eod = e;

        kpis.removeAll();
        kpis.add(kpi("Net sales", Money.fmt(e.netSales()), true));
        kpis.add(kpi("Sales", String.valueOf(e.saleCount()), false));
        kpis.add(kpi("Items sold", String.valueOf(e.itemsSold()), false));
        kpis.add(kpi("Refunds", Money.fmt(e.refunds()), false));
        kpis.add(kpi("GST collected", Money.fmt(e.gstCollected()), false));

        takings.removeAll();
        int r = 0;
        r = row(takings, r, "Gross sales (incl GST)", Money.fmt(e.grossSales()), false);
        r = row(takings, r, "Refunds (" + e.refundCount() + ")", "-" + Money.fmt(e.refunds()), false);
        r = row(takings, r, "Net sales", Money.fmt(e.netSales()), true);
        r = row(takings, r, "EFTPOS settled", Money.fmt(e.eftposTotal()), false);
        r = row(takings, r, "Member savings given", Money.fmt(e.memberSavings()), false);
        r = row(takings, r, "Cash rounding", Money.signed(e.roundingTotal()), false);
        row(takings, r, "GST collected (sales less refunds)", Money.fmt(e.gstCollected()), false);

        drawer.removeAll();
        r = 0;
        r = row(drawer, r, "Opening float", Money.fmt(e.cashFloat()), false);
        r = row(drawer, r, "Cash sales", "+" + Money.fmt(e.cashSales()), false);
        r = row(drawer, r, "Cash refunds", "-" + Money.fmt(e.cashRefunds()), false);
        row(drawer, r, "Expected in drawer", Money.fmt(e.expectedCash()), true);

        kpis.revalidate();
        takings.revalidate();
        drawer.revalidate();
        repaint();
        showVariance();
    }

    private static JPanel kpi(String name, String value, boolean lead) {
        JPanel p = Ui.card(new BorderLayout());
        if (lead) {
            p.setBackground(Theme.TEAL);
            p.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        }
        JLabel n = Ui.label(name, Font.BOLD, 13);
        n.setForeground(lead ? new Color(0xD7ECEC) : Theme.MUTED);
        JLabel v = Ui.label(value, Font.BOLD, 28);
        v.setForeground(lead ? Color.WHITE : Theme.INK);
        p.add(n, BorderLayout.NORTH);
        p.add(v, BorderLayout.CENTER);
        return p;
    }

    private static int row(JPanel p, int r, String name, String value, boolean strong) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = r; c.fill = GridBagConstraints.HORIZONTAL; c.insets = new Insets(0, 0, 0, 0);
        c.gridx = 0; c.weightx = 1;
        JLabel n = Ui.label(name, strong ? Font.BOLD : Font.PLAIN, strong ? 17 : 15);
        JLabel v = Ui.value(value, strong ? 17 : 15);
        if (!strong) v.setFont(Theme.font(Font.PLAIN, 15));
        for (JLabel l : new JLabel[]{n, v}) {
            l.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.RULE),
                    BorderFactory.createEmptyBorder(7, 0, 7, 0)));
        }
        p.add(n, c);
        c.gridx = 1; c.weightx = 0;
        p.add(v, c);
        return r + 1;
    }

    private void showVariance() {
        BigDecimal c = Money.parse(counted.getText());
        if (eod == null || c == null) {
            variance.setText("Count the drawer and enter the total to check it balances.");
            variance.setForeground(Theme.MUTED);
            variance.setFont(Theme.font(Font.PLAIN, 13));
            return;
        }
        BigDecimal diff = c.subtract(eod.expectedCash());
        variance.setFont(Theme.font(Font.BOLD, 16));
        if (diff.signum() == 0) {
            variance.setText("Drawer balances exactly.");
            variance.setForeground(Theme.GOOD);
        } else {
            variance.setText("Drawer is " + (diff.signum() > 0 ? "over" : "short") + " by " + Money.fmt(diff.abs()) + ".");
            variance.setForeground(Theme.BAD);
        }
    }

    private void printReport() {
        if (eod == null) return;
        String store = null;
        try {
            store = ctx.store().name();
        } catch (RuntimeException ignored) {
            // print without the store name
        }
        new ReceiptDialog(this, "End of day " + eod.date(),
                ReceiptFormatter.endOfDay(eod, store, Money.parse(counted.getText())), "Close").setVisible(true);
    }
}
