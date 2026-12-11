package nz.kiwitill.desktop.ui;

import nz.kiwitill.desktop.AppContext;
import nz.kiwitill.desktop.model.Models.Product;
import nz.kiwitill.desktop.util.Money;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/** Stock on hand, low-stock alerts and stock adjustments (deliveries, stocktakes, damage). */
public class InventoryFrame extends JFrame {

    private final AppContext ctx;
    private List<Product> all = new ArrayList<>();
    private final List<Product> shown = new ArrayList<>();
    private final JTextField search = new JTextField(22);
    private final JCheckBox lowOnly = new JCheckBox("Low stock only");
    private final JLabel summary = Ui.muted(" ");
    private final Model model = new Model();
    private final JTable table = new JTable(model) {
        @Override
        public Component prepareRenderer(TableCellRenderer r, int row, int col) {
            Component c = super.prepareRenderer(r, row, col);
            if (!isRowSelected(row)) {
                Product p = shown.get(convertRowIndexToModel(row));
                Color alt = UIManager.getColor("Table.alternateRowColor");
                c.setBackground(p.lowStock() ? Theme.WARN_SOFT : row % 2 == 1 && alt != null ? alt : Color.WHITE);
                c.setForeground(col == 5 && p.lowStock() ? Theme.BAD : Theme.INK);
            }
            return c;
        }
    };

    public InventoryFrame(AppContext ctx) {
        super("Wine Land - Inventory");
        this.ctx = ctx;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        tools.setOpaque(false);
        search.setFont(Theme.font(Font.PLAIN, 15));
        search.setToolTipText("Search name, barcode or category");
        tools.add(Ui.label("Search", Font.BOLD, 14));
        tools.add(search);
        lowOnly.setOpaque(false);
        tools.add(lowOnly);
        JButton adjust = Ui.button("Adjust stock", Ui.Kind.PRIMARY);
        JButton refresh = Ui.button("Refresh", Ui.Kind.NORMAL);
        tools.add(adjust);
        tools.add(refresh);

        Ui.styleTable(table, 3, 4, 5, 6);
        int[] widths = {130, 300, 90, 80, 80, 80, 90, 110};
        for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);

        JPanel card = Ui.card(new BorderLayout(0, 10));
        card.add(tools, BorderLayout.NORTH);
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        card.add(summary, BorderLayout.SOUTH);

        JPanel body = new JPanel(new BorderLayout());
        body.setBackground(Theme.BG);
        body.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        body.add(card);

        JPanel root = new JPanel(new BorderLayout());
        root.add(Ui.header("Inventory", "Stock on hand and reorder alerts"), BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        root.add(Ui.keyHints("Enter Adjust selected", "F5 Refresh", "Esc Close"), BorderLayout.SOUTH);
        setContentPane(root);

        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filter(); }
            public void removeUpdate(DocumentEvent e) { filter(); }
            public void changedUpdate(DocumentEvent e) { filter(); }
        });
        lowOnly.addActionListener(e -> filter());
        adjust.addActionListener(e -> adjustSelected());
        refresh.addActionListener(e -> load());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) adjustSelected();
            }
        });
        Ui.bindKey(getRootPane(), "F5", this::load);
        Ui.bindKey(getRootPane(), "ESCAPE", this::dispose);
        Ui.bindKey(getRootPane(), "ENTER", this::adjustSelected);

        load();
        setSize(1100, 700);
        setLocationRelativeTo(null);
    }

    private void load() {
        List<Product> list = Ui.call(this, () -> ctx.backend().products(""));
        if (list != null) all = list;
        filter();
    }

    private void filter() {
        String q = search.getText().trim().toLowerCase();
        shown.clear();
        for (Product p : all) {
            if (lowOnly.isSelected() && !p.lowStock()) continue;
            if (!q.isEmpty() && !(p.name().toLowerCase().contains(q) || p.barcode().startsWith(q)
                    || p.category().toLowerCase().contains(q))) continue;
            shown.add(p);
        }
        model.fireTableDataChanged();
        long low = all.stream().filter(Product::lowStock).count();
        summary.setText(all.size() + " products  ·  " + low + " at or below their reorder level (highlighted)");
    }

    private void adjustSelected() {
        int r = table.getSelectedRow();
        if (r < 0) {
            Ui.info(this, "Select a product first.");
            return;
        }
        if (CommandCentre.managerApproves(this, ctx)) return;
        Product p = shown.get(table.convertRowIndexToModel(r));

        JComboBox<String> reason = new JComboBox<>(new String[]{"Delivery received", "Stocktake correction", "Damaged", "Theft or loss"});
        JSpinner delta = new JSpinner(new SpinnerNumberModel(12, -9999, 9999, 1));
        delta.setFont(Theme.font(Font.BOLD, 18));
        JLabel preview = Ui.label(" ", Font.BOLD, 14);
        Runnable update = () -> preview.setText("New stock: " + (p.stockQty() + (Integer) delta.getValue()));
        delta.addChangeListener(e -> update.run());
        reason.addActionListener(e -> {
            String s = (String) reason.getSelectedItem();
            if ((s.startsWith("Damaged") || s.startsWith("Theft")) && (Integer) delta.getValue() > 0) delta.setValue(-1);
        });
        update.run();

        JPanel form = new JPanel(new GridLayout(0, 1, 0, 6));
        form.setPreferredSize(new Dimension(380, 230));
        form.add(Ui.label(p.name(), Font.BOLD, 16));
        form.add(Ui.muted("On hand now: " + p.stockQty() + "   ·   Reorder at: " + p.reorderLevel()));
        form.add(Ui.label("Reason", Font.BOLD, 13));
        form.add(reason);
        form.add(Ui.label("Change (+ to add, - to remove)", Font.BOLD, 13));
        form.add(delta);
        form.add(preview);
        int ok = JOptionPane.showConfirmDialog(this, form, "Adjust stock", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (ok != JOptionPane.OK_OPTION) return;
        int d = (Integer) delta.getValue();
        if (d == 0) return;
        if (Ui.call(this, () -> ctx.backend().adjustStock(p.id(), d, (String) reason.getSelectedItem())) != null) load();
    }

    private class Model extends AbstractTableModel {
        private final String[] cols = {"Barcode", "Product", "Category", "Price", "Member", "In stock", "Reorder at", "Status"};

        public int getRowCount() { return shown.size(); }
        public int getColumnCount() { return cols.length; }
        public String getColumnName(int c) { return cols[c]; }

        public Object getValueAt(int r, int c) {
            Product p = shown.get(r);
            return switch (c) {
                case 0 -> p.barcode();
                case 1 -> p.name() + (p.r18() ? "  [R18]" : "");
                case 2 -> p.category();
                case 3 -> Money.fmt(p.price());
                case 4 -> p.memberPrice() == null ? "-" : Money.fmt(p.memberPrice());
                case 5 -> p.stockQty();
                case 6 -> p.reorderLevel();
                default -> p.stockQty() == 0 ? "OUT OF STOCK" : p.lowStock() ? "Reorder" : "OK";
            };
        }
    }
}
