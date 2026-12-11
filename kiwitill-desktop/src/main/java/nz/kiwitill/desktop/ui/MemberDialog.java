package nz.kiwitill.desktop.ui;

import nz.kiwitill.desktop.AppContext;
import nz.kiwitill.desktop.model.Models.Member;
import nz.kiwitill.desktop.util.Loyalty;
import nz.kiwitill.desktop.util.Money;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * Member pop-up (F7 in Point of Sale): search by phone or name, see the member's details,
 * points and vouchers, then "Add to sale".
 */
public class MemberDialog extends JDialog {

    private final AppContext ctx;
    final JTextField search = new JTextField(16);
    private final DefaultListModel<Member> results = new DefaultListModel<>();
    final JList<Member> list = new JList<>(results);
    private final JLabel name = Ui.label(" ", Font.BOLD, 22);
    private final JLabel phone = Ui.label(" ", Font.PLAIN, 15);
    private final JLabel email = Ui.label(" ", Font.PLAIN, 15);
    private final JLabel points = Ui.label(" ", Font.BOLD, 18);
    private final JProgressBar progress = new JProgressBar(0, Loyalty.POINTS_FOR_VOUCHER);
    private final JLabel vouchers = Ui.label(" ", Font.BOLD, 15);
    private final JButton ok = Ui.button("Add to sale", Ui.Kind.PRIMARY);
    private Member chosen;

    public MemberDialog(JFrame owner, AppContext ctx, String query) {
        super(owner, "Loyalty member", true);
        this.ctx = ctx;

        // search row
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        top.setOpaque(false);
        top.add(Ui.label("Phone or name", Font.BOLD, 14));
        search.setFont(Theme.font(Font.PLAIN, 16));
        search.setText(query == null ? "" : query);
        top.add(search);
        JButton find = Ui.button("Search", Ui.Kind.NORMAL);
        top.add(find);
        find.addActionListener(e -> runSearch());
        search.addActionListener(e -> runSearch());

        // results list (left)
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setFont(Theme.font(Font.PLAIN, 15));
        list.setFixedCellHeight(34);
        list.setCellRenderer((l, m, i, sel, focus) -> {
            JLabel c = new JLabel("  " + m.name() + "   " + m.phone());
            c.setOpaque(true);
            c.setFont(Theme.font(Font.PLAIN, 15));
            c.setBackground(sel ? Theme.TEAL : Color.WHITE);
            c.setForeground(sel ? Color.WHITE : Theme.INK);
            return c;
        });
        list.addListSelectionListener(e -> showDetails(list.getSelectedValue()));
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) choose();
            }
        });
        JScrollPane listScroll = new JScrollPane(list);
        listScroll.setPreferredSize(new Dimension(250, 230));

        // details card (right)
        JPanel card = Ui.card(new GridBagLayout());
        card.setPreferredSize(new Dimension(320, 230));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1; c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(2, 0, 2, 0);
        card.add(name, c);
        card.add(phone, c);
        card.add(email, c);
        c.insets = new Insets(12, 0, 2, 0);
        card.add(points, c);
        c.insets = new Insets(2, 0, 2, 0);
        progress.setStringPainted(false);
        progress.setPreferredSize(new Dimension(200, 12));
        card.add(progress, c);
        card.add(Ui.muted("<html>2 points for every sale over $25<br>100 points = $10 voucher<br>Sale over $200 = $10 voucher</html>"), c);
        c.insets = new Insets(10, 0, 2, 0);
        vouchers.setForeground(Theme.TEAL);
        card.add(vouchers, c);
        c.weighty = 1;
        card.add(new JLabel(" "), c);

        JPanel middle = new JPanel(new BorderLayout(12, 0));
        middle.setOpaque(false);
        middle.add(listScroll, BorderLayout.WEST);
        middle.add(card, BorderLayout.CENTER);

        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setBackground(Theme.BG);
        body.setBorder(BorderFactory.createEmptyBorder(14, 16, 8, 16));
        body.add(top, BorderLayout.NORTH);
        body.add(middle, BorderLayout.CENTER);

        JButton cancel = Ui.button("Cancel", Ui.Kind.NORMAL);
        cancel.addActionListener(e -> dispose());
        ok.addActionListener(e -> choose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        buttons.setBackground(Theme.BG);
        buttons.add(cancel);
        buttons.add(ok);

        JPanel root = new JPanel(new BorderLayout());
        root.add(Ui.header("Loyalty member", null), BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);
        Ui.bindKey(getRootPane(), "ESCAPE", this::dispose);

        showDetails(null);
        if (!search.getText().isBlank()) runSearch();
        pack();
        setLocationRelativeTo(owner);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                if (results.isEmpty()) search.requestFocusInWindow();
                else list.requestFocusInWindow();
            }
        });
    }

    void runSearch() {
        String q = search.getText().trim();
        if (q.isEmpty()) return;
        List<Member> found = Ui.call(this, () -> ctx.backend().members(q));
        if (found == null) return;
        results.clear();
        found.forEach(results::addElement);
        if (found.isEmpty()) {
            showDetails(null);
            name.setText("No member found");
            phone.setText("Sign them up in Members (F7 on the Command Centre).");
        } else {
            list.setSelectedIndex(0);   // shows the first match's details
            list.requestFocusInWindow();
            getRootPane().setDefaultButton(ok);   // Enter now adds the member
        }
    }

    private void showDetails(Member m) {
        ok.setEnabled(m != null);
        if (m == null) {
            name.setText("Search for a member");
            phone.setText(" ");
            email.setText(" ");
            points.setText(" ");
            progress.setValue(0);
            vouchers.setText(" ");
            return;
        }
        name.setText(m.name());
        phone.setText("Phone: " + m.phone());
        email.setText("Email: " + (m.email() == null ? "-" : m.email()));
        points.setText(m.points() + " / " + Loyalty.POINTS_FOR_VOUCHER + " points");
        progress.setValue(m.points());
        vouchers.setText(m.vouchers() == 0 ? "No vouchers yet"
                : m.vouchers() + " x " + Money.fmt(Loyalty.VOUCHER_VALUE) + " voucher" + (m.vouchers() > 1 ? "s" : ""));
    }

    private void choose() {
        chosen = list.getSelectedValue();
        if (chosen != null) dispose();
    }

    /** Shows the pop-up; returns the member to add to the sale, or null if cancelled. */
    public static Member choose(JFrame owner, AppContext ctx, String query) {
        MemberDialog d = new MemberDialog(owner, ctx, query);
        d.setVisible(true);
        return d.chosen;
    }
}
