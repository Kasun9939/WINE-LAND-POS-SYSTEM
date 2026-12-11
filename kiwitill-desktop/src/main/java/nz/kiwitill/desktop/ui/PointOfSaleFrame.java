package nz.kiwitill.desktop.ui;

import nz.kiwitill.desktop.AppContext;
import nz.kiwitill.desktop.backend.BackendException;
import nz.kiwitill.desktop.model.Models.CartLine;
import nz.kiwitill.desktop.model.Models.CheckoutRequest;
import nz.kiwitill.desktop.model.Models.Member;
import nz.kiwitill.desktop.model.Models.Product;
import nz.kiwitill.desktop.model.Models.Quote;
import nz.kiwitill.desktop.model.Models.QuoteLine;
import nz.kiwitill.desktop.model.Models.Receipt;
import nz.kiwitill.desktop.util.Loyalty;
import nz.kiwitill.desktop.util.Money;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The checkout screen. Scan or pick products on the left; the current sale, totals and
 * payment buttons are on the right. Prices are always worked out by the backend (quote).
 */
public class PointOfSaleFrame extends JFrame {

    /** One line in the cart. */
    static final class Item {
        final Product product;
        int qty;

        Item(Product product, int qty) {
            this.product = product;
            this.qty = qty;
        }
    }

    private final AppContext ctx;
    private List<Product> allProducts = new ArrayList<>();
    private final List<Product> shown = new ArrayList<>();
    private String category = "All";

    final List<Item> cart = new ArrayList<>();
    Member member;
    boolean ageVerified;
    Quote quote;

    // left
    final JTextField scan = new JTextField();
    private final JPanel categories = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
    private final ProductModel productModel = new ProductModel();
    final JTable productTable = new JTable(productModel);
    // right
    private final JTextField memberField = new JTextField(12);
    private final JLabel memberLabel = Ui.muted("No member on this sale");
    private final JButton memberButton = Ui.button("Member (F7)", Ui.Kind.NORMAL);
    private final CartModel cartModel = new CartModel();
    final JTable cartTable = new JTable(cartModel);
    private final JLabel items = Ui.value("0", 15);
    private final JLabel savings = Ui.value(Money.fmt(Money.ZERO), 15);
    private final JLabel gst = Ui.value(Money.fmt(Money.ZERO), 15);
    private final JLabel total = Ui.value(Money.fmt(Money.ZERO), 40);
    private final JLabel notice = new JLabel(" ");
    private final JButton cashBtn = Ui.button("F4  Cash", Ui.Kind.NORMAL);
    private final JButton eftposBtn = Ui.button("F8  EFTPOS", Ui.Kind.PRIMARY);

    public PointOfSaleFrame(AppContext ctx) {
        super("Wine Land - Point of Sale");
        this.ctx = ctx;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                closeTill();
            }

            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                scan.requestFocusInWindow();
            }
        });

        String sub = ctx.user() + "  ·  " + storeName();
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.add(Ui.header("Point of Sale", sub), BorderLayout.NORTH);
        JPanel body = new JPanel(new BorderLayout(12, 0));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        body.add(left(), BorderLayout.CENTER);
        body.add(right(), BorderLayout.EAST);
        root.add(body, BorderLayout.CENTER);
        // bottom bar: press the key, or click the hint
        root.add(Ui.keyBar(
                new Ui.KeyHint("Enter", "Add item", this::scanEntered),
                new Ui.KeyHint("\u2191\u2193", "Pick product", null),
                new Ui.KeyHint("F4", "Cash", () -> pay("CASH")),
                new Ui.KeyHint("F8", "EFTPOS", () -> pay("EFTPOS")),
                new Ui.KeyHint("F7", "Member", this::openMember),
                new Ui.KeyHint("+/-", "Quantity", () -> changeSelectedQty(1)),
                new Ui.KeyHint("Del", "Remove line", this::removeSelected),
                new Ui.KeyHint("F10", "Void sale", this::voidSale),
                new Ui.KeyHint("Esc", "Close", this::closeTill)), BorderLayout.SOUTH);
        setContentPane(root);

        Ui.bindKey(getRootPane(), "F4", () -> pay("CASH"));
        Ui.bindKey(getRootPane(), "F8", () -> pay("EFTPOS"));
        Ui.bindKey(getRootPane(), "F10", this::voidSale);
        Ui.bindKey(getRootPane(), "F7", this::openMember);   // F11 is taken by macOS (Show Desktop)
        Ui.bindKey(getRootPane(), "ESCAPE", this::closeTill);
        Ui.bindKey(getRootPane(), "ADD", () -> changeSelectedQty(1));
        Ui.bindKey(getRootPane(), "SUBTRACT", () -> changeSelectedQty(-1));
        Ui.bindKey(getRootPane(), "control EQUALS", () -> changeSelectedQty(1));
        Ui.bindKey(getRootPane(), "control MINUS", () -> changeSelectedQty(-1));

        loadProducts();
        render();
        setSize(1280, 800);
        setMinimumSize(new Dimension(1050, 680));
        setLocationRelativeTo(null);
    }

    private String storeName() {
        try {
            return ctx.store().name();
        } catch (BackendException e) {
            return "";
        }
    }

    // ------------------------------------------------------------------ left

    private JPanel left() {
        JPanel p = Ui.card(new BorderLayout(0, 8));

        JPanel top = new JPanel(new BorderLayout(8, 4));
        top.setOpaque(false);
        top.add(Ui.label("Scan barcode or type to search", Font.BOLD, 13), BorderLayout.NORTH);
        scan.setFont(Theme.font(Font.PLAIN, 22));
        scan.setPreferredSize(new Dimension(200, 46));
        top.add(scan, BorderLayout.CENTER);
        JButton add = Ui.button("Add", Ui.Kind.PRIMARY);
        add.addActionListener(e -> scanEntered());
        top.add(add, BorderLayout.EAST);
        categories.setOpaque(false);
        top.add(categories, BorderLayout.SOUTH);
        p.add(top, BorderLayout.NORTH);

        scan.addActionListener(e -> scanEntered());
        scan.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filter(); }
            public void removeUpdate(DocumentEvent e) { filter(); }
            public void changedUpdate(DocumentEvent e) { filter(); }
        });
        // arrow keys in the scan box move through the product list
        scan.getInputMap().put(KeyStroke.getKeyStroke("DOWN"), "next");
        scan.getInputMap().put(KeyStroke.getKeyStroke("UP"), "prev");
        scan.getActionMap().put("next", moveSelection(1));
        scan.getActionMap().put("prev", moveSelection(-1));

        Ui.styleTable(productTable, 3, 4, 5);
        productTable.setRowHeight(34);
        productTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] widths = {150, 300, 80, 80, 80, 60, 50};
        for (int i = 0; i < widths.length; i++) productTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        productTable.getColumnModel().getColumn(6).setCellRenderer(new TagRenderer());
        productTable.getColumnModel().getColumn(5).setCellRenderer(new StockRenderer());
        productTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) addSelected();
            }
        });
        productTable.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"), "add");
        productTable.getActionMap().put("add", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { addSelected(); }
        });
        p.add(new JScrollPane(productTable), BorderLayout.CENTER);
        p.add(Ui.muted("Double-click a product, or select it and press Enter, to add it to the sale."), BorderLayout.SOUTH);
        return p;
    }

    private AbstractAction moveSelection(int step) {
        return new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                int n = productTable.getRowCount();
                if (n == 0) return;
                int r = Math.max(0, Math.min(n - 1, productTable.getSelectedRow() + step));
                productTable.setRowSelectionInterval(r, r);
                productTable.scrollRectToVisible(productTable.getCellRect(r, 0, true));
            }
        };
    }

    private void loadProducts() {
        List<Product> list = Ui.call(this, () -> ctx.backend().products(""));
        if (list == null) return;
        allProducts = list;
        Set<String> cats = new LinkedHashSet<>();
        cats.add("All");
        list.forEach(p -> cats.add(p.category()));
        categories.removeAll();
        ButtonGroup group = new ButtonGroup();
        for (String c : cats) {
            JToggleButton b = new JToggleButton(c, c.equals(category));
            b.setFont(Theme.font(Font.BOLD, 13));
            b.setFocusable(false);
            b.addActionListener(e -> { category = c; filter(); });
            group.add(b);
            categories.add(b);
        }
        categories.revalidate();
        filter();
    }

    private void filter() {
        String q = scan.getText().trim().toLowerCase();
        shown.clear();
        for (Product p : allProducts) {
            boolean catOk = category.equals("All") || p.category().equals(category);
            boolean textOk = q.isEmpty() || p.name().toLowerCase().contains(q) || p.barcode().startsWith(q);
            if (catOk && textOk) shown.add(p);
        }
        productModel.fireTableDataChanged();
        if (!shown.isEmpty()) productTable.setRowSelectionInterval(0, 0);
    }

    /** Enter in the scan box: a barcode adds straight away; otherwise add the highlighted product. */
    void scanEntered() {
        String v = scan.getText().trim();
        if (v.matches("\\d{8,14}")) {
            Product p = Ui.call(this, () -> ctx.backend().byBarcode(v));
            if (p != null) { scan.setText(""); addToCart(p); }
            return;
        }
        if (v.isEmpty() && productTable.getSelectedRow() < 0) return;
        addSelected();
    }

    private void addSelected() {
        int r = productTable.getSelectedRow();
        if (r < 0) {
            Ui.error(this, "No product matches. Try another name or barcode.");
            return;
        }
        Product p = shown.get(productTable.convertRowIndexToModel(r));
        scan.setText("");
        addToCart(p);
        scan.requestFocusInWindow();
    }

    // ------------------------------------------------------------------ right

    private JPanel right() {
        JPanel p = Ui.card(new BorderLayout(0, 10));
        p.setPreferredSize(new Dimension(460, 600));

        // member
        JPanel mem = new JPanel(new BorderLayout(6, 4));
        mem.setBackground(Theme.TEAL_SOFT);
        mem.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        memberField.setFont(Theme.font(Font.PLAIN, 15));
        memberField.setToolTipText("Member phone or name, then Enter");
        memberField.addActionListener(e -> memberAction());
        memberButton.addActionListener(e -> memberAction());
        mem.add(memberField, BorderLayout.CENTER);
        mem.add(memberButton, BorderLayout.EAST);
        mem.add(memberLabel, BorderLayout.SOUTH);

        JPanel head = new JPanel(new BorderLayout(0, 8));
        head.setOpaque(false);
        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);
        titleRow.add(Ui.label("Current sale", Font.BOLD, 20), BorderLayout.WEST);
        JButton voidBtn = Ui.button("F10  Void", Ui.Kind.DANGER);
        voidBtn.addActionListener(e -> voidSale());
        titleRow.add(voidBtn, BorderLayout.EAST);
        head.add(titleRow, BorderLayout.NORTH);
        head.add(mem, BorderLayout.CENTER);
        p.add(head, BorderLayout.NORTH);

        // cart
        Ui.styleTable(cartTable, 0, 2, 3);
        cartTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] widths = {40, 230, 80, 90};
        for (int i = 0; i < widths.length; i++) cartTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        cartTable.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("DELETE"), "remove");
        cartTable.getActionMap().put("remove", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { removeSelected(); }
        });
        JPanel cartPanel = new JPanel(new BorderLayout(0, 6));
        cartPanel.setOpaque(false);
        cartPanel.add(new JScrollPane(cartTable), BorderLayout.CENTER);
        JPanel lineButtons = new JPanel(new GridLayout(1, 3, 6, 0));
        lineButtons.setOpaque(false);
        JButton minus = Ui.button("−  Qty", Ui.Kind.NORMAL);
        JButton plus = Ui.button("+  Qty", Ui.Kind.NORMAL);
        JButton remove = Ui.button("Remove", Ui.Kind.NORMAL);
        minus.addActionListener(e -> changeSelectedQty(-1));
        plus.addActionListener(e -> changeSelectedQty(1));
        remove.addActionListener(e -> removeSelected());
        lineButtons.add(minus);
        lineButtons.add(plus);
        lineButtons.add(remove);
        cartPanel.add(lineButtons, BorderLayout.SOUTH);
        p.add(cartPanel, BorderLayout.CENTER);

        // totals + pay
        JPanel bottom = new JPanel(new GridBagLayout());
        bottom.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(2, 0, 2, 0);
        addRow(bottom, c, 0, "Items", items);
        addRow(bottom, c, 1, "Member savings", savings);
        addRow(bottom, c, 2, "GST included (15%)", gst);
        savings.setForeground(Theme.TEAL);
        JLabel tl = Ui.label("TOTAL", Font.BOLD, 18);
        c.gridy = 3; c.gridx = 0; c.weightx = 0; c.anchor = GridBagConstraints.SOUTHWEST;
        bottom.add(tl, c);
        c.gridx = 1; c.weightx = 1;
        bottom.add(total, c);
        notice.setFont(Theme.font(Font.BOLD, 13));
        notice.setOpaque(true);
        notice.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        c.gridy = 4; c.gridx = 0; c.gridwidth = 2; c.insets = new Insets(6, 0, 6, 0);
        bottom.add(notice, c);
        JPanel pay = new JPanel(new GridLayout(1, 2, 10, 0));
        pay.setOpaque(false);
        for (JButton b : new JButton[]{cashBtn, eftposBtn}) {
            b.setFont(Theme.font(Font.BOLD, 20));
            b.setPreferredSize(new Dimension(180, 64));
            pay.add(b);
        }
        cashBtn.addActionListener(e -> pay("CASH"));
        eftposBtn.addActionListener(e -> pay("EFTPOS"));
        c.gridy = 5;
        bottom.add(pay, c);
        c.gridy = 6;
        bottom.add(Ui.muted("Prices include GST. Cash totals round to the nearest 10c."), c);
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private static void addRow(JPanel p, GridBagConstraints c, int row, String name, JLabel value) {
        c.gridy = row; c.gridx = 0; c.weightx = 0; c.gridwidth = 1;
        p.add(Ui.label(name, Font.PLAIN, 15), c);
        c.gridx = 1; c.weightx = 1;
        p.add(value, c);
    }

    // ------------------------------------------------------------------ cart

    private int inCart(long productId) {
        return cart.stream().filter(i -> i.product.id() == productId).mapToInt(i -> i.qty).sum();
    }

    void addToCart(Product p) {
        if (p.r18() && !ageVerified) {
            if (!askForId(p)) return;
            ageVerified = true;
        }
        if (inCart(p.id()) >= p.stockQty()) {
            Ui.error(this, "Only " + p.stockQty() + " x " + p.name() + " in stock.");
            return;
        }
        Item existing = cart.stream().filter(i -> i.product.id() == p.id()).findFirst().orElse(null);
        if (existing != null) existing.qty++;
        else cart.add(new Item(p, 1));
        int row = cart.indexOf(existing != null ? existing : cart.get(cart.size() - 1));
        reprice();
        cartTable.setRowSelectionInterval(row, row);
    }

    /**
     * Sale and Supply of Alcohol: the customer must be 18 or over.
     * The cashier types the date of birth from the customer's ID and the till works out the age.
     * Asked once per sale, on the first R18 item.
     */
    private boolean askForId(Product p) {
        DateTimeFormatter nzDate = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

        DateOfBirthField dobField = new DateOfBirthField();   // three boxes: DD / MM / YYYY
        JLabel error = new JLabel(" ");
        error.setForeground(Theme.BAD);
        error.setFont(Theme.font(Font.BOLD, 13));

        JLabel head = new JLabel("R18: check ID");
        head.setFont(Theme.font(Font.BOLD, 22));
        head.setOpaque(true);
        head.setBackground(Theme.WARN);
        head.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        JPanel msg = new JPanel(new BorderLayout(0, 10));
        msg.add(head, BorderLayout.NORTH);
        JPanel middle = new JPanel(new BorderLayout(0, 6));
        middle.add(new JLabel("<html>Item: <b>" + p.name() + "</b><br><br>Date of birth from the customer's ID:</html>"), BorderLayout.NORTH);
        middle.add(dobField, BorderLayout.CENTER);
        msg.add(middle, BorderLayout.CENTER);
        msg.add(error, BorderLayout.SOUTH);

        String[] options = {"Check age", "No ID: refuse"};
        while (true) {
            int c = JOptionPane.showOptionDialog(this, msg, "ID check", JOptionPane.DEFAULT_OPTION,
                    JOptionPane.WARNING_MESSAGE, null, options, options[0]);
            if (c != 0) {
                Ui.info(this, "Sale of R18 item refused: no valid ID.");
                return false;
            }

            LocalDate dob;
            try {
                dob = LocalDate.parse(dobField.getText().trim(), nzDate);
            } catch (DateTimeParseException e) {
                error.setText("Fill in all three boxes, e.g. 09 06 2000");
                continue;   // show the pop-up again
            }
            LocalDate today = LocalDate.now();
            if (dob.isAfter(today) || dob.isBefore(today.minusYears(120))) {
                error.setText("That date of birth isn't possible. Check the ID.");
                continue;
            }

            int age = Period.between(dob, today).getYears();
            if (age < 18) {
                Ui.error(this, "Customer is " + age + " (born " + dob.format(nzDate) + ").\n"
                        + "Under 18: R18 items can't be sold.");
                return false;
            }
            return true;   // 18 or over: the item goes into the current sale
        }
    }

    void changeSelectedQty(int step) {
        int r = cartTable.getSelectedRow();
        if (r < 0 && !cart.isEmpty()) r = cart.size() - 1;
        if (r < 0) return;
        Item i = cart.get(r);
        int q = i.qty + step;
        if (q > i.product.stockQty()) {
            Ui.error(this, "Only " + i.product.stockQty() + " in stock.");
            return;
        }
        if (q <= 0) cart.remove(r);
        else i.qty = q;
        reprice();
        if (!cart.isEmpty()) {
            int sel = Math.min(r, cart.size() - 1);
            cartTable.setRowSelectionInterval(sel, sel);
        }
    }

    private void removeSelected() {
        int r = cartTable.getSelectedRow();
        if (r < 0) return;
        cart.remove(r);
        reprice();
    }

    void voidSale() {
        if (cart.isEmpty()) return;
        int c = JOptionPane.showConfirmDialog(this, "Void this sale and clear all items?", "Void sale",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (c == JOptionPane.YES_OPTION) resetSale();
    }

    private void resetSale() {
        cart.clear();
        member = null;
        ageVerified = false;
        quote = null;
        memberField.setText("");
        render();
        scan.requestFocusInWindow();
    }

    private void closeTill() {
        if (!cart.isEmpty()) {
            int c = JOptionPane.showConfirmDialog(this, "There's a sale in progress. Void it and close?",
                    "Close Point of Sale", JOptionPane.YES_NO_OPTION);
            if (c != JOptionPane.YES_OPTION) return;
        }
        dispose();
    }

    List<CartLine> lines() {
        return cart.stream().map(i -> new CartLine(i.product.id(), i.qty)).toList();
    }

    /** Ask the backend to price the cart (member prices, GST), then redraw. */
    void reprice() {
        if (cart.isEmpty()) {
            quote = null;
        } else {
            Quote q = Ui.call(this, () -> ctx.backend().quote(lines(), member == null ? null : member.id(), "EFTPOS"));
            if (q != null) quote = q;
        }
        render();
    }

    private void render() {
        cartModel.fireTableDataChanged();
        productModel.fireTableDataChanged();
        int count = cart.stream().mapToInt(i -> i.qty).sum();
        items.setText(String.valueOf(count));
        savings.setText(quote == null || quote.memberSavings().signum() == 0 ? Money.fmt(Money.ZERO)
                : "-" + Money.fmt(quote.memberSavings()));
        gst.setText(Money.fmt(quote == null ? Money.ZERO : quote.gst()));
        total.setText(Money.fmt(quote == null ? Money.ZERO : quote.total()));

        if (quote != null && quote.taxInvoice()) {
            notice.setText("Over $200: the receipt prints as a TAX INVOICE");
            notice.setBackground(Theme.WARN);
            notice.setForeground(Theme.INK);
        } else if (ageVerified) {
            notice.setText("ID checked for R18 items in this sale");
            notice.setBackground(Theme.TEAL_SOFT);
            notice.setForeground(Theme.INK);
        } else {
            notice.setText(" ");
            notice.setBackground(Theme.PANEL);
        }
        boolean canPay = !cart.isEmpty() && quote != null;
        cashBtn.setEnabled(canPay);
        eftposBtn.setEnabled(canPay);

        if (member == null) {
            memberLabel.setText("No member on this sale");
            memberButton.setText("Member (F7)");
        } else {
            memberLabel.setText("★ " + member.name() + " · " + member.points() + " points · "
                    + member.vouchers() + " voucher(s) · member prices on");
            memberButton.setText("Remove");
        }
    }

    // ----------------------------------------------------------------- member

    /** Member button: removes the member if one is on the sale, otherwise opens the member pop-up. */
    private void memberAction() {
        if (member != null) {
            member = null;
            reprice();
            return;
        }
        openMember();
    }

    /** F7: the member pop-up. Whatever is typed in the member box is searched straight away. */
    void openMember() {
        Member m = MemberDialog.choose(this, ctx, memberField.getText().trim());
        if (m == null) return;
        member = m;
        memberField.setText("");
        reprice();
        scan.requestFocusInWindow();
    }

    // ---------------------------------------------------------------- payment

    void pay(String method) {
        if (cart.isEmpty()) return;
        Quote q = Ui.call(this, () -> ctx.backend().quote(lines(), member == null ? null : member.id(), method));
        if (q == null) return;
        CheckoutRequest template = new CheckoutRequest(lines(), member == null ? null : member.id(), method,
                null, ageVerified, false, null, null);
        PaymentDialog d = new PaymentDialog(this, ctx, q, template);
        d.setVisible(true);
        Receipt r = d.receipt();
        if (r == null) return;
        Member before = member;   // remember who it was before the sale is cleared
        resetSale();
        loadProducts();
        if (before != null) showPoints(before, r);
        new ReceiptDialog(this, r).setVisible(true);
        scan.requestFocusInWindow();
    }

    /** After a member's sale: points earned, points now, and any new $10 voucher. */
    private void showPoints(Member before, Receipt r) {
        List<Member> found = Ui.call(this, () -> ctx.backend().members(before.phone()));
        Member now = found == null ? null
                : found.stream().filter(m -> m.id() == before.id()).findFirst().orElse(null);
        if (now == null) return;

        StringBuilder msg = new StringBuilder();
        if (r.pointsEarned() > 0) {
            msg.append(now.name()).append(" earned ").append(r.pointsEarned()).append(" points from this sale.");
        } else {
            msg.append("No points from this sale (points are for sales over $25).");
        }
        msg.append("\n\nPoints now: ").append(now.points()).append(" / ").append(Loyalty.POINTS_FOR_VOUCHER);
        int bigSpend = Loyalty.bigSpendVouchers(r.total());
        int fromPoints = now.vouchers() - before.vouchers() - bigSpend;
        if (bigSpend > 0) {
            msg.append("\n\nSpent over ").append(Money.fmt(Loyalty.BIG_SPEND_OVER)).append(" in one sale: a ")
                    .append(Money.fmt(Loyalty.VOUCHER_VALUE)).append(" voucher has been added!");
        }
        if (fromPoints > 0) {
            msg.append("\n\nReached ").append(Loyalty.POINTS_FOR_VOUCHER).append(" points: a ")
                    .append(Money.fmt(Loyalty.VOUCHER_VALUE)).append(" voucher has been added!");
        }
        msg.append("\nVouchers: ").append(now.vouchers());
        JOptionPane.showMessageDialog(this, msg.toString(), "Loyalty points", JOptionPane.INFORMATION_MESSAGE);
    }

    // ----------------------------------------------------------- table models

    private class ProductModel extends AbstractTableModel {
        private final String[] cols = {"Barcode", "Product", "Category", "Price", "Member", "Stock", ""};

        public int getRowCount() { return shown.size(); }
        public int getColumnCount() { return cols.length; }
        public String getColumnName(int c) { return cols[c]; }

        public Object getValueAt(int r, int c) {
            Product p = shown.get(r);
            return switch (c) {
                case 0 -> p.barcode();
                case 1 -> p.name();
                case 2 -> p.category();
                case 3 -> Money.fmt(p.price());
                case 4 -> p.memberPrice() == null ? "" : Money.fmt(p.memberPrice());
                case 5 -> p.stockQty() - inCart(p.id());
                default -> p.r18() ? "R18" : "";
            };
        }
    }

    private class CartModel extends AbstractTableModel {
        private final String[] cols = {"Qty", "Item", "Price", "Total"};

        public int getRowCount() { return cart.size(); }
        public int getColumnCount() { return cols.length; }
        public String getColumnName(int c) { return cols[c]; }

        public Object getValueAt(int r, int c) {
            Item i = cart.get(r);
            BigDecimal unit = i.product.price();
            if (quote != null) {
                for (QuoteLine l : quote.lines()) if (l.productId() == i.product.id()) unit = l.unitPrice();
            }
            return switch (c) {
                case 0 -> i.qty;
                case 1 -> i.product.name();
                case 2 -> Money.fmt(unit);
                default -> Money.fmt(unit.multiply(BigDecimal.valueOf(i.qty)));
            };
        }
    }

    /** Yellow "R18" tag. (A plain JLabel, so the yellow doesn't leak into other rows.) */
    private static class TagRenderer implements javax.swing.table.TableCellRenderer {
        private final JLabel l = new JLabel("", SwingConstants.CENTER);

        TagRenderer() {
            l.setOpaque(true);
            l.setFont(Theme.font(Font.BOLD, 12));
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int r, int c) {
            boolean tag = "R18".equals(v);
            l.setText(tag ? "R18" : "");
            Color alt = javax.swing.UIManager.getColor("Table.alternateRowColor");
            l.setBackground(sel ? t.getSelectionBackground() : tag ? Theme.WARN : (r % 2 == 1 && alt != null ? alt : Color.WHITE));
            l.setForeground(sel ? Color.WHITE : Theme.INK);
            return l;
        }
    }

    /** Stock count in red when low. */
    private class StockRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int r, int c) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, focus, r, c);
            l.setHorizontalAlignment(SwingConstants.RIGHT);
            Product p = shown.get(t.convertRowIndexToModel(r));
            if (!sel) l.setForeground(p.lowStock() ? Theme.BAD : Theme.INK);
            l.setFont(Theme.font(p.lowStock() ? Font.BOLD : Font.PLAIN, 14));
            return l;
        }
    }
}