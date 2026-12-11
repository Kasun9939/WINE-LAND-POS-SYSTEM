package nz.kiwitill.desktop.ui;

import nz.kiwitill.desktop.AppContext;
import nz.kiwitill.desktop.model.Models.Staff;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/** Staff sign-in with a PIN. */
public class LoginDialog extends JDialog {

    private Staff result;
    final JComboBox<Staff> staff = new JComboBox<>(AppContext.STAFF.toArray(new Staff[0]));
    final JPasswordField pin = new JPasswordField(8);
    private final JLabel error = new JLabel(" ");

    public LoginDialog(Frame owner, AppContext ctx) {
        super(owner, "Wine Land - sign in", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel top = new JPanel(new BorderLayout(14, 0));
        top.setBackground(Theme.TEAL);
        top.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        top.add(new JLabel(Icons.of("logo", 56)), BorderLayout.WEST);
        JPanel words = new JPanel(new GridBagLayout());
        words.setOpaque(false);
        JLabel name = new JLabel("Wine Land");
        name.setFont(Theme.font(Font.BOLD, 30));
        name.setForeground(Color.WHITE);
        JLabel sub = new JLabel(storeName(ctx));
        sub.setForeground(new Color(0xD7ECEC));
        GridBagConstraints w = new GridBagConstraints();
        w.gridx = 0; w.anchor = GridBagConstraints.WEST;
        words.add(name, w);
        words.add(sub, w);
        top.add(words, BorderLayout.CENTER);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 0, 5, 10);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;

        c.gridx = 0; c.gridy = 0; form.add(Ui.label("Staff member", Font.BOLD, 14), c);
        c.gridx = 1; c.weightx = 1; staff.setFont(Theme.font(Font.PLAIN, 15)); form.add(staff, c);
        c.gridx = 0; c.gridy = 1; c.weightx = 0; form.add(Ui.label("PIN", Font.BOLD, 14), c);
        c.gridx = 1; pin.setFont(Theme.font(Font.PLAIN, 18)); form.add(pin, c);
        c.gridx = 0; c.gridy = 2; c.gridwidth = 2;
        error.setForeground(Theme.BAD);
        error.setFont(Theme.font(Font.BOLD, 13));
        form.add(error, c);
        c.gridy = 3;
        form.add(Ui.muted("Sample logins: Sam (cashier) PIN 1111, Priya (manager) PIN 1234"), c);
        c.gridy = 4;
        form.add(Ui.muted("Connected to: " + ctx.backend().describe()), c);

        JButton ok = Ui.button("Sign in", Ui.Kind.PRIMARY);
        JButton cancel = Ui.button("Exit", Ui.Kind.NORMAL);
        ok.addActionListener(e -> attempt());
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel();
        buttons.setBackground(Color.WHITE);
        buttons.add(cancel);
        buttons.add(ok);

        JPanel root = new JPanel(new BorderLayout());
        root.add(top, BorderLayout.NORTH);
        root.add(form, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(ok);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowOpened(java.awt.event.WindowEvent e) {
                pin.requestFocusInWindow();
            }
        });
    }

    private static String storeName(AppContext ctx) {
        try {
            return ctx.store().name();
        } catch (RuntimeException e) {
            return "Point of sale";
        }
    }

    private void attempt() {
        Staff s = (Staff) staff.getSelectedItem();
        if (s != null && s.pin().equals(new String(pin.getPassword()))) {
            result = s;
            dispose();
        } else {
            error.setText("That PIN doesn't match. Try again.");
            pin.setText("");
            pin.requestFocusInWindow();
        }
    }

    /** Shows the dialog and returns the signed-in staff member, or null if cancelled. */
    public static Staff ask(Frame owner, AppContext ctx) {
        LoginDialog d = new LoginDialog(owner, ctx);
        d.setVisible(true);
        return d.result;
    }
}
