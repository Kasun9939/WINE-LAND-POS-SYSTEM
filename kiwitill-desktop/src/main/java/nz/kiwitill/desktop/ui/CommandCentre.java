package nz.kiwitill.desktop.ui;

import nz.kiwitill.desktop.AppContext;
import nz.kiwitill.desktop.backend.BackendException;
import nz.kiwitill.desktop.model.Models;
import nz.kiwitill.desktop.model.Models.EndOfDay;
import nz.kiwitill.desktop.model.Models.Staff;
import nz.kiwitill.desktop.model.Models.StoreInfo;
import nz.kiwitill.desktop.util.Money;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The main menu: one big button (and function key) per area of the till.
 * F2 Point of Sale, F3 End of Day, F5 Inventory, F6 Reporting, F7 Members, F9 Maintenance.
 */
public class CommandCentre extends JFrame {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("dd/MM/yyyy  HH:mm:ss");

    private final AppContext ctx;
    private final Map<String, Window> open = new HashMap<>();
    private final JLabel userLabel = new JLabel();
    private final JLabel modeLabel = new JLabel();
    private final JLabel clock = new JLabel();
    private final JLabel storeLines = new JLabel();
    private final JLabel todaySales = Ui.value("-", 30);
    private final JLabel todayCount = Ui.value("-", 22);
    private final JLabel todayLow = Ui.value("-", 22);
    private final JLabel todayGst = Ui.value("-", 22);

    public CommandCentre(AppContext ctx) {
        super("Wine Land Command Centre");
        this.ctx = ctx;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                exit();
            }
        });
        setJMenuBar(menu());

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.add(titleBand(), BorderLayout.NORTH);
        root.add(brandPanel(), BorderLayout.CENTER);
        root.add(bottom(), BorderLayout.SOUTH);
        setContentPane(root);

        Ui.bindKey(getRootPane(), "F2", this::openPos);
        Ui.bindKey(getRootPane(), "F3", this::openEndOfDay);
        Ui.bindKey(getRootPane(), "F5", this::openInventory);
        Ui.bindKey(getRootPane(), "F6", this::openReporting);
        Ui.bindKey(getRootPane(), "F7", this::openMembers);
        Ui.bindKey(getRootPane(), "F9", this::openMaintenance);

        new Timer(1000, e -> clock.setText(LocalDateTime.now().format(CLOCK))).start();
        clock.setText(LocalDateTime.now().format(CLOCK));
        refresh();

        setMinimumSize(new Dimension(1000, 660));
        setSize(1180, 760);
        setLocationRelativeTo(null);
    }

    // ------------------------------------------------------------------ layout

    private JMenuBar menu() {
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu("File");
        file.add(item("Point of Sale (F2)", this::openPos));
        file.addSeparator();
        file.add(item("Log out", this::logout));
        file.add(item("Exit", this::exit));
        JMenu system = new JMenu("System");
        system.add(item("Maintenance (F9)", this::openMaintenance));
        system.add(item("Refresh today's figures", this::refresh));
        JMenu help = new JMenu("Help");
        help.add(item("Keyboard shortcuts", () -> Ui.info(this,
                """
                        Command Centre:  F2 Point of Sale, F3 End of Day, F5 Inventory, F6 Reporting, F7 Members, F9 Maintenance
                        
                        Point of Sale:  Enter add item, F4 Cash, F8 EFTPOS, F10 Void sale, + / - quantity,
                        Delete remove line, F7 member, Esc close""")));
        help.add(item("About Wine Land", () -> Ui.info(this,
                """
                        Wine Land 1.0 - point of sale and retail management for NZ stores.
                        Java 21 Swing desktop client for the Wine Land Spring Boot server.
                        Portfolio project.""")));
        bar.add(file);
        bar.add(system);
        bar.add(help);
        return bar;
    }

    private static JMenuItem item(String text, Runnable r) {
        JMenuItem i = new JMenuItem(text);
        i.addActionListener(e -> r.run());
        return i;
    }

    private JPanel titleBand() {
        JPanel band = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 12));
        band.setBackground(Theme.TEAL);
        JLabel a = new JLabel("Wine Land ");
        a.setFont(Theme.font(Font.BOLD, 30));
        a.setForeground(Color.WHITE);
        JLabel b = new JLabel("Command Centre");
        b.setFont(Theme.font(Font.BOLD, 30));
        b.setForeground(Theme.WARN);
        band.add(a);
        band.add(b);
        return band;
    }

    /** Centre area: logo and store details on the left, today's figures on the right. */
    private JPanel brandPanel() {
        JPanel p = createJPanel();

        // left: logo + wordmark + store
        JPanel brand = new JPanel(new GridBagLayout());
        brand.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.gridy = 0; c.gridheight = 2; c.insets = new Insets(0, 0, 0, 18);
        brand.add(new JLabel(Icons.of("logo", 120)), c);
        JLabel word = new JLabel("WINE LAND POS SYSTEM");
        word.setFont(Theme.font(Font.BOLD, 56));
        word.setForeground(Theme.TEAL);
        c.gridx = 1; c.gridheight = 1; c.anchor = GridBagConstraints.SOUTHWEST; c.insets = new Insets(0, 0, 0, 0);
        brand.add(word, c);
        JLabel tag = new JLabel("Point of Sale & Retail Management");
        tag.setFont(Theme.font(Font.BOLD, 24));
        tag.setForeground(Theme.INK);
        c.gridy = 1; c.anchor = GridBagConstraints.NORTHWEST;
        brand.add(tag, c);
        JPanel bar = new JPanel();
        bar.setBackground(Theme.WARN);
        bar.setPreferredSize(new Dimension(420, 5));
        bar.setMinimumSize(new Dimension(420, 5));
        c.gridy = 2; c.insets = new Insets(10, 0, 22, 0);
        brand.add(bar, c);
        storeLines.setFont(Theme.font(Font.PLAIN, 15));
        storeLines.setForeground(Theme.INK);
        c.gridx = 0; c.gridy = 3; c.gridwidth = 2; c.insets = new Insets(0, 4, 0, 0);
        brand.add(storeLines, c);

        GridBagConstraints o = new GridBagConstraints();
        o.gridx = 0; o.weightx = 1; o.anchor = GridBagConstraints.WEST;
        p.add(brand, o);

        // right: today card
        JPanel today = Ui.card(new GridBagLayout());
        today.setPreferredSize(new Dimension(300, 300));
        GridBagConstraints t = new GridBagConstraints();
        t.gridx = 0; t.fill = GridBagConstraints.HORIZONTAL; t.weightx = 1; t.anchor = GridBagConstraints.WEST;
        t.insets = new Insets(2, 0, 2, 0);
        today.add(Ui.label("Today at a glance", Font.BOLD, 17), t);
        t.insets = new Insets(10, 0, 0, 0);
        today.add(Ui.muted("Net sales"), t);
        t.insets = new Insets(0, 0, 0, 0);
        todaySales.setHorizontalAlignment(SwingConstants.LEFT);
        todaySales.setForeground(Theme.TEAL);
        today.add(todaySales, t);
        today.add(stat("Sales", todayCount), t);
        today.add(stat("GST collected", todayGst), t);
        today.add(stat("Low-stock lines", todayLow), t);
        JButton refresh = Ui.button("Refresh", Ui.Kind.NORMAL);
        refresh.addActionListener(e -> refresh());
        t.insets = new Insets(12, 0, 0, 0);
        t.fill = GridBagConstraints.NONE;
        today.add(refresh, t);
        o.gridx = 1; o.weightx = 0; o.anchor = GridBagConstraints.EAST;
        p.add(today, o);
        return p;
    }

    private static JPanel createJPanel() {
        JPanel p = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0;
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setPaint(new GradientPaint(0, 0, Color.WHITE, 0, getHeight(), new Color(0xE8EEF0)));
                g.fillRect(0, 0, getWidth(), getHeight());
                // soft receipt-roll shape behind the figures card
                g.setColor(new Color(11, 93, 99, 18));
                g.fillOval(getWidth() - 520, -120, 640, 640);
            }
        };
        p.setBorder(BorderFactory.createEmptyBorder(20, 40, 20, 40));
        return p;
    }

    private static JPanel stat(String name, JLabel value) {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.RULE),
                BorderFactory.createEmptyBorder(6, 0, 6, 0)));
        JLabel l = Ui.label(name, Font.PLAIN, 15);
        row.add(l, BorderLayout.WEST);
        row.add(value, BorderLayout.EAST);
        return row;
    }

    private JPanel bottom() {
        JPanel south = new JPanel(new BorderLayout());
        south.setBackground(Theme.BG);

        JPanel strip = new JPanel(new BorderLayout());
        strip.setBackground(Theme.BG);
        strip.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        userLabel.setFont(Theme.font(Font.BOLD, 17));
        userLabel.setForeground(Theme.INK);
        strip.add(userLabel, BorderLayout.WEST);
        modeLabel.setFont(Theme.font(Font.PLAIN, 14));
        modeLabel.setForeground(Theme.TEAL);
        strip.add(modeLabel, BorderLayout.EAST);
        south.add(strip, BorderLayout.NORTH);

        JPanel tiles = new JPanel(new GridLayout(1, 8, 10, 0));
        tiles.setBackground(Theme.BG);
        tiles.setBorder(BorderFactory.createEmptyBorder(0, 14, 10, 14));
        tiles.add(tile("till", "Point of Sale", "F2", this::openPos));
        tiles.add(tile("calendar", "End of Day", "F3", this::openEndOfDay));
        tiles.add(tile("boxes", "Inventory", "F5", this::openInventory));
        tiles.add(tile("chart", "Reporting", "F6", this::openReporting));
        tiles.add(tile("people", "Members", "F7", this::openMembers));
        tiles.add(tile("gear", "Maintenance", "F9", this::openMaintenance));
        tiles.add(tile("lock", "Logout", "", this::logout));
        tiles.add(tile("exit", "Exit", "", this::exit));
        south.add(tiles, BorderLayout.CENTER);

        JPanel status = new JPanel(new BorderLayout());
        status.setBackground(new Color(0xDDE3E6));
        status.setBorder(BorderFactory.createEmptyBorder(4, 14, 4, 14));
        JLabel left = Ui.muted("Wine Land 1.0  ·  Java desktop client");
        status.add(left, BorderLayout.WEST);
        clock.setFont(Theme.font(Font.PLAIN, 13));
        status.add(clock, BorderLayout.EAST);
        south.add(status, BorderLayout.SOUTH);
        return south;
    }

    /** One of the big menu buttons along the bottom. */
    private JButton tile(String icon, String name, String key, Runnable action) {
        String text = "<html><center><b>" + name + "</b>" + (key.isEmpty() ? "<br>&nbsp;" : "<br>" + key) + "</center></html>";
        JButton b = new JButton(text, Icons.of(icon, 52)) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean hot = getModel().isRollover() || isFocusOwner();
                g.setPaint(new GradientPaint(0, 0, Color.WHITE, 0, getHeight(), hot ? new Color(0xCFE6E6) : Theme.TEAL_SOFT));
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                g.setColor(hot ? Theme.TEAL : new Color(0xB9C9CC));
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                if (hot) g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 15, 15);
                g.dispose();
                super.paintComponent(g0);
            }
        };
        b.setVerticalTextPosition(SwingConstants.BOTTOM);
        b.setHorizontalTextPosition(SwingConstants.CENTER);
        b.setFont(Theme.font(Font.PLAIN, 15));
        b.setForeground(Theme.INK);
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setRolloverEnabled(true);
        b.setOpaque(false);
        b.setPreferredSize(new Dimension(120, 124));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> action.run());
        return b;
    }

    // ----------------------------------------------------------------- actions

    /** Updates the store details, the signed-in user and today's figures. */
    public void refresh() {
        Staff u = ctx.user();
        userLabel.setText(u == null ? "" : "Signed in: " + u);
        modeLabel.setText((ctx.isDemo() ? "● Demo mode - sample data, nothing saved" : "● Connected: " + ctx.backend().describe()));
        modeLabel.setForeground(ctx.isDemo() ? new Color(0x8A6D00) : Theme.TEAL);
        try {
            StoreInfo s = ctx.store();
            storeLines.setText("<html><b>" + esc(s.name()) + "</b><br>" + esc(s.address()) + "<br>GST No. " + esc(s.gstNumber()) + "</html>");
            storeLines.setMinimumSize(storeLines.getPreferredSize());
            EndOfDay eod = ctx.backend().endOfDay(LocalDate.now());
            todaySales.setText(Money.fmt(eod.netSales()));
            todayCount.setText(String.valueOf(eod.saleCount()));
            todayGst.setText(Money.fmt(eod.gstCollected()));
            long low = ctx.backend().products("").stream().filter(Models.Product::lowStock).count();
            todayLow.setText(String.valueOf(low));
            todayLow.setForeground(low > 0 ? Theme.BAD : Theme.INK);
        } catch (BackendException e) {
            storeLines.setText("<html><b>Not connected</b><br>" + esc(e.getMessage()) + "</html>");
            storeLines.setMinimumSize(storeLines.getPreferredSize());
            todaySales.setText("-");
        }
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;");
    }

    /** Opens a module window, or brings it to the front if it's already open. */
    private void openWindow(String key, Supplier<Window> factory) {
        Window w = open.get(key);
        if (w != null && w.isDisplayable()) {
            w.toFront();
            return;
        }
        w = factory.get();
        w.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                refresh();
            }
        });
        open.put(key, w);
        w.setVisible(true);
    }

    public void openPos() { openWindow("pos", () -> new PointOfSaleFrame(ctx)); }
    public void openEndOfDay() { openWindow("eod", () -> new EndOfDayFrame(ctx)); }
    public void openInventory() { openWindow("inv", () -> new InventoryFrame(ctx)); }
    public void openReporting() { openWindow("rep", () -> new ReportingFrame(ctx)); }
    public void openMembers() { openWindow("mem", () -> new MembersFrame(ctx, null)); }

    public void openMaintenance() {
        if (managerApproves(this, ctx)) return;
        MaintenanceDialog d = new MaintenanceDialog(this, ctx);
        d.setVisible(true);
        if (d.changed()) {
            open.values().forEach(Window::dispose);
            open.clear();
            refresh();
        }
    }

    private void logout() {
        open.values().forEach(Window::dispose);
        open.clear();
        setVisible(false);
        Staff s = LoginDialog.ask(null, ctx);
        if (s == null) System.exit(0);
        ctx.setUser(s);
        refresh();
        setVisible(true);
    }

    private void exit() {
        int c = JOptionPane.showConfirmDialog(this, "Close Wine Land?", "Exit", JOptionPane.YES_NO_OPTION);
        if (c == JOptionPane.YES_OPTION) System.exit(0);
    }

    /** Managers pass straight through; a cashier needs a manager to enter their PIN. */
    public static boolean managerApproves(java.awt.Component parent, AppContext ctx) {
        if (ctx.user() != null && ctx.user().isManager()) return false;
        JPasswordField pin = new JPasswordField(8);
        int c = JOptionPane.showConfirmDialog(parent, new Object[]{"Manager PIN needed:", pin}, "Manager approval",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (c != JOptionPane.OK_OPTION) return true;
        if (AppContext.isManagerPin(new String(pin.getPassword()))) return false;
        Ui.error(parent, "That isn't a manager PIN.");
        return true;
    }
}