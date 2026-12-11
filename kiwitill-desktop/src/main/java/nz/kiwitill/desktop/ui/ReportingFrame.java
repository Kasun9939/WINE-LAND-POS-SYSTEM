package nz.kiwitill.desktop.ui;

import nz.kiwitill.desktop.AppContext;
import nz.kiwitill.desktop.model.Models.CartLine;
import nz.kiwitill.desktop.model.Models.Receipt;
import nz.kiwitill.desktop.model.Models.ReceiptLine;
import nz.kiwitill.desktop.util.Money;
import nz.kiwitill.desktop.util.ReceiptFormatter;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.print.PrinterException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Recent receipts: look one up, reprint it, or refund items from it. */
public class ReportingFrame extends JFrame {

    private final AppContext ctx;
    private List<Receipt> receipts = new ArrayList<>();
    private final ReceiptsModel model = new ReceiptsModel();
    final JTable table = new JTable(model);
    private final JTextArea preview = new JTextArea();
    private final JTextField find = new JTextField(14);
    private final JButton refundBtn = Ui.button("Refund items...", Ui.Kind.PRIMARY);
    private Receipt selected;

    public ReportingFrame(AppContext ctx) {
        super("Wine Land - Reporting");
        this.ctx = ctx;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        // left: list
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tools.setOpaque(false);
        tools.add(Ui.label("Receipt no.", Font.BOLD, 14));
        find.setFont(Theme.font(Font.PLAIN, 15));
        tools.add(find);
        JButton findBtn = Ui.button("Find", Ui.Kind.NORMAL);
        JButton refresh = Ui.button("Refresh", Ui.Kind.NORMAL);
        tools.add(findBtn);
        tools.add(refresh);
        Ui.styleTable(table, 4);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] widths = {110, 150, 80, 80, 90};
        for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && table.getSelectedRow() >= 0) show(receipts.get(table.getSelectedRow()));
        });
        JPanel list = Ui.card(new BorderLayout(0, 10));
        list.add(tools, BorderLayout.NORTH);
        list.add(new JScrollPane(table), BorderLayout.CENTER);
        list.add(Ui.muted("Today's and recent receipts, newest first."), BorderLayout.SOUTH);

        // right: receipt
        preview.setEditable(false);
        preview.setFont(new Font(Theme.MONO, Font.PLAIN, 13));
        preview.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        preview.setText("Select a receipt to see it here.");
        JButton print = Ui.button("Reprint", Ui.Kind.NORMAL);
        print.addActionListener(e -> {
            try {
                if (selected != null) preview.print();
            } catch (PrinterException ex) {
                Ui.error(this, "Printing failed: " + ex.getMessage());
            }
        });
        refundBtn.setEnabled(false);
        refundBtn.addActionListener(e -> refund());
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        actions.add(print);
        actions.add(refundBtn);
        JPanel right = Ui.card(new BorderLayout(0, 10));
        right.add(Ui.label("Receipt", Font.BOLD, 16), BorderLayout.NORTH);
        JScrollPane ps = new JScrollPane(preview);
        ps.setPreferredSize(new Dimension(420, 400));
        right.add(ps, BorderLayout.CENTER);
        right.add(actions, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, list, right);
        split.setResizeWeight(0.55);
        split.setBorder(null);
        split.setOpaque(false);

        JPanel body = new JPanel(new BorderLayout());
        body.setBackground(Theme.BG);
        body.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        body.add(split);

        JPanel root = new JPanel(new BorderLayout());
        root.add(Ui.header("Reporting", "Receipts, reprints and refunds"), BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        root.add(Ui.keyHints("F5 Refresh", "F8 Refund", "Esc Close"), BorderLayout.SOUTH);
        setContentPane(root);

        findBtn.addActionListener(e -> findReceipt());
        find.addActionListener(e -> findReceipt());
        refresh.addActionListener(e -> load());
        Ui.bindKey(getRootPane(), "F5", this::load);
        Ui.bindKey(getRootPane(), "F8", this::refund);
        Ui.bindKey(getRootPane(), "ESCAPE", this::dispose);

        load();
        setSize(1150, 720);
        setLocationRelativeTo(null);
    }

    private void load() {
        List<Receipt> list = Ui.call(this, () -> ctx.backend().recentSales(50));
        if (list == null) return;
        receipts = list;
        model.fireTableDataChanged();
        if (!receipts.isEmpty()) table.setRowSelectionInterval(0, 0);
    }

    private void findReceipt() {
        String no = find.getText().trim().toUpperCase();
        if (no.isEmpty()) return;
        Receipt r = Ui.call(this, () -> ctx.backend().sale(no));
        if (r != null) {
            table.clearSelection();
            show(r);
        }
    }

    private void show(Receipt r) {
        selected = r;
        preview.setText(ReceiptFormatter.receipt(r));
        preview.setCaretPosition(0);
        boolean canRefund = !r.isRefund() && r.lines().stream().anyMatch(l -> l.qty() > l.refundedQty());
        refundBtn.setEnabled(canRefund);
    }

    void refund() {
        if (selected == null || !refundBtn.isEnabled()) return;
        RefundDialog d = new RefundDialog(this, selected);
        d.setVisible(true);
        if (d.result != null) {
            new ReceiptDialog(this, d.result).setVisible(true);
            String no = selected.receiptNo();
            load();
            Receipt again = Ui.call(this, () -> ctx.backend().sale(no));
            if (again != null) show(again);
        }
    }

    /** Pick quantities to refund, a reason and the manager PIN. */
    class RefundDialog extends JDialog {
        Receipt result;
        final int[] pick;
        final JPasswordField pin = new JPasswordField(8);
        final JComboBox<String> reason = new JComboBox<>(new String[]{"Customer return", "Damaged or faulty", "Wrong item sold", "Price error"});
        private final JLabel total = Ui.value(Money.fmt(Money.ZERO), 26);
        private final Receipt sale;

        RefundDialog(JFrame owner, Receipt sale) {
            super(owner, "Refund " + sale.receiptNo(), true);
            this.sale = sale;
            pick = new int[sale.lines().size()];

            AbstractTableModel m = new AbstractTableModel() {
                final String[] cols = {"Item", "Price", "Bought", "Refunded", "Refund qty"};
                public int getRowCount() { return sale.lines().size(); }
                public int getColumnCount() { return cols.length; }
                public String getColumnName(int c) { return cols[c]; }
                public Class<?> getColumnClass(int c) { return c == 4 ? Integer.class : Object.class; }
                public boolean isCellEditable(int r, int c) { return c == 4; }
                public Object getValueAt(int r, int c) {
                    ReceiptLine l = sale.lines().get(r);
                    return switch (c) {
                        case 0 -> l.name();
                        case 1 -> Money.fmt(l.unitPrice());
                        case 2 -> l.qty();
                        case 3 -> l.refundedQty();
                        default -> pick[r];
                    };
                }
                public void setValueAt(Object v, int r, int c) {
                    ReceiptLine l = sale.lines().get(r);
                    int q = v instanceof Integer i ? i : 0;
                    pick[r] = Math.max(0, Math.min(q, l.qty() - l.refundedQty()));
                    fireTableRowsUpdated(r, r);
                    updateTotal();
                }
            };
            JTable t = new JTable(m);
            Ui.styleTable(t, 1, 2, 3);
            t.getColumnModel().getColumn(0).setPreferredWidth(260);
            t.setSurrendersFocusOnKeystroke(true);
            JScrollPane sp = new JScrollPane(t);
            sp.setPreferredSize(new Dimension(560, 160));

            JPanel form = new JPanel(new GridBagLayout());
            form.setBackground(Color.WHITE);
            form.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0; c.gridwidth = 2; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1; c.insets = new Insets(4, 0, 4, 0);
            form.add(Ui.muted("Receipt " + sale.receiptNo() + " · " + ReceiptFormatter.displayTime(sale.createdAt())
                    + " · paid " + sale.paymentMethod() + ".  Type the quantity coming back in the last column."), c);
            form.add(sp, c);
            c.gridwidth = 1; c.weightx = 0;
            c.gridy = 2; form.add(Ui.label("Reason", Font.BOLD, 14), c);
            c.gridx = 1; c.weightx = 1; form.add(reason, c);
            c.gridx = 0; c.gridy = 3; c.weightx = 0; form.add(Ui.label("Manager PIN", Font.BOLD, 14), c);
            c.gridx = 1; c.weightx = 1; pin.setFont(Theme.font(Font.PLAIN, 16)); form.add(pin, c);
            c.gridx = 0; c.gridy = 4; c.weightx = 0; form.add(Ui.label("Refund total", Font.BOLD, 16), c);
            c.gridx = 1; c.weightx = 1; total.setForeground(Theme.TEAL); form.add(total, c);
            c.gridx = 0; c.gridy = 5; c.gridwidth = 2;
            form.add(Ui.muted("CASH".equals(sale.paymentMethod()) ? "Cash refunds round to the nearest 10c."
                    : "The refund goes back to the customer's card."), c);

            JButton cancel = Ui.button("Cancel", Ui.Kind.NORMAL);
            JButton go = Ui.button("Refund", Ui.Kind.PRIMARY);
            cancel.addActionListener(e -> dispose());
            go.addActionListener(e -> {
                if (t.isEditing()) t.getCellEditor().stopCellEditing();
                submit();
            });
            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
            buttons.add(cancel);
            buttons.add(go);

            JPanel root = new JPanel(new BorderLayout());
            root.add(Ui.header("Refund", sale.receiptNo()), BorderLayout.NORTH);
            root.add(form, BorderLayout.CENTER);
            root.add(buttons, BorderLayout.SOUTH);
            setContentPane(root);
            Ui.bindKey(getRootPane(), "ESCAPE", this::dispose);
            pack();
            setLocationRelativeTo(owner);
        }

        void updateTotal() {
            BigDecimal sum = Money.ZERO;
            for (int i = 0; i < pick.length; i++) {
                sum = sum.add(sale.lines().get(i).unitPrice().multiply(BigDecimal.valueOf(pick[i])));
            }
            total.setText(Money.fmt(sum));
        }

        void submit() {
            List<CartLine> lines = new ArrayList<>();
            for (int i = 0; i < pick.length; i++) {
                if (pick[i] > 0) lines.add(new CartLine(sale.lines().get(i).productId(), pick[i]));
            }
            if (lines.isEmpty()) {
                Ui.info(this, "Enter how many of each item are coming back.");
                return;
            }
            Receipt r = Ui.call(this, () -> ctx.backend().refund(sale.receiptNo(), lines,
                    new String(pin.getPassword()), (String) reason.getSelectedItem()));
            if (r != null) {
                result = r;
                dispose();
            }
        }
    }

    private class ReceiptsModel extends AbstractTableModel {
        private final String[] cols = {"Receipt", "Time", "Type", "Paid by", "Total"};

        public int getRowCount() { return receipts.size(); }
        public int getColumnCount() { return cols.length; }
        public String getColumnName(int c) { return cols[c]; }

        public Object getValueAt(int r, int c) {
            Receipt x = receipts.get(r);
            return switch (c) {
                case 0 -> x.receiptNo();
                case 1 -> ReceiptFormatter.displayTime(x.createdAt());
                case 2 -> x.isRefund() ? "Refund" : x.taxInvoice() ? "Tax invoice" : "Sale";
                case 3 -> x.paymentMethod();
                default -> (x.isRefund() ? "-" : "") + Money.fmt(x.total());
            };
        }
    }
}
