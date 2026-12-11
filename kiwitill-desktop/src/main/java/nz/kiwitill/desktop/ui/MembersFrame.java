package nz.kiwitill.desktop.ui;

import nz.kiwitill.desktop.AppContext;
import nz.kiwitill.desktop.model.Models.Member;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Loyalty members: search and sign up. Members get member prices and 1 point per dollar. */
public class MembersFrame extends JFrame {

    private final AppContext ctx;
    private List<Member> members = new ArrayList<>();
    private final JTextField search = new JTextField(20);
    private final Model model = new Model();
    private final JTable table = new JTable(model);
    final JTextField name = new JTextField(18);
    final JTextField phone = new JTextField(18);
    final JTextField email = new JTextField(18);

    public MembersFrame(AppContext ctx, Consumer<Member> onPick) {
        super("Wine Land - Members");
        this.ctx = ctx;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tools.setOpaque(false);
        tools.add(Ui.label("Search name or phone", Font.BOLD, 14));
        search.setFont(Theme.font(Font.PLAIN, 15));
        tools.add(search);
        Ui.styleTable(table, 3);
        table.getColumnModel().getColumn(0).setPreferredWidth(200);
        table.getColumnModel().getColumn(2).setPreferredWidth(220);
        JPanel list = Ui.card(new BorderLayout(0, 10));
        list.add(tools, BorderLayout.NORTH);
        list.add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel form = Ui.card(new GridBagLayout());
        form.setPreferredSize(new Dimension(340, 400));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1; c.insets = new Insets(3, 0, 3, 0);
        form.add(Ui.label("Sign up a new member", Font.BOLD, 17), c);
        form.add(Ui.label("Full name", Font.BOLD, 13), c);
        form.add(name, c);
        form.add(Ui.label("Mobile (e.g. 0211234567)", Font.BOLD, 13), c);
        form.add(phone, c);
        form.add(Ui.label("Email (optional)", Font.BOLD, 13), c);
        form.add(email, c);
        JButton create = Ui.button("Create member", Ui.Kind.PRIMARY);
        c.insets = new Insets(12, 0, 3, 0);
        form.add(create, c);
        c.weighty = 1;
        form.add(Ui.muted(" "), c);
        create.addActionListener(e -> signUp());

        JPanel body = new JPanel(new BorderLayout(12, 0));
        body.setBackground(Theme.BG);
        body.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        body.add(list, BorderLayout.CENTER);
        body.add(form, BorderLayout.EAST);

        JPanel root = new JPanel(new BorderLayout());
        root.add(Ui.header("Members", "Loyalty club: member prices and 1 point per dollar"), BorderLayout.NORTH);
        root.add(body, BorderLayout.CENTER);
        root.add(Ui.keyHints("Esc Close"), BorderLayout.SOUTH);
        setContentPane(root);
        Ui.bindKey(getRootPane(), "ESCAPE", this::dispose);

        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { load(); }
            public void removeUpdate(DocumentEvent e) { load(); }
            public void changedUpdate(DocumentEvent e) { load(); }
        });
        load();
        setSize(1000, 620);
        setLocationRelativeTo(null);
    }

    private void load() {
        List<Member> list = Ui.call(this, () -> ctx.backend().members(search.getText()));
        if (list == null) return;
        members = list;
        model.fireTableDataChanged();
    }

    void signUp() {
        String p = phone.getText().replaceAll("\\s", "");
        Member m = Ui.call(this, () -> ctx.backend().addMember(name.getText(), p, email.getText()));
        if (m == null) return;
        Ui.info(this, m.name() + " is now a member.");
        name.setText("");
        phone.setText("");
        email.setText("");
        load();
    }

    private class Model extends AbstractTableModel {
        private final String[] cols = {"Name", "Phone", "Email", "Points"};

        public int getRowCount() { return members.size(); }
        public int getColumnCount() { return cols.length; }
        public String getColumnName(int c) { return cols[c]; }

        public Object getValueAt(int r, int c) {
            Member m = members.get(r);
            return switch (c) {
                case 0 -> m.name();
                case 1 -> m.phone();
                case 2 -> m.email() == null ? "" : m.email();
                default -> m.points();
            };
        }
    }
}
