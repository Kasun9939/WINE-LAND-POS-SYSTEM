package nz.kiwitill.desktop.ui;

import nz.kiwitill.desktop.AppContext;
import nz.kiwitill.desktop.Settings;
import nz.kiwitill.desktop.backend.BackendException;
import nz.kiwitill.desktop.backend.RestBackend;
import nz.kiwitill.desktop.model.Models.StoreInfo;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;

/** Till settings: run against the Wine Land server, or offline in demo mode. Manager only. */
public class MaintenanceDialog extends JDialog {

    private final AppContext ctx;
    private final JRadioButton server = new JRadioButton("Wine Land server (real data, saved in the database)");
    private final JRadioButton demo = new JRadioButton("Demo mode (sample data, nothing saved)");
    private final JTextField url = new JTextField(28);
    private final JLabel status = new JLabel(" ");
    private boolean changed;

    public MaintenanceDialog(JFrame owner, AppContext ctx) {
        super(owner, "Maintenance", true);
        this.ctx = ctx;
        Settings s = ctx.settings();
        ButtonGroup g = new ButtonGroup();
        g.add(server);
        g.add(demo);
        server.setSelected(!ctx.isDemo());
        demo.setSelected(ctx.isDemo());
        server.setOpaque(false);
        demo.setOpaque(false);
        url.setText(s.serverUrl());
        url.setFont(Theme.font(Font.PLAIN, 15));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1; c.insets = new Insets(4, 0, 4, 0);
        form.add(Ui.label("Connect the till to", Font.BOLD, 15), c);
        form.add(server, c);
        form.add(demo, c);
        c.insets = new Insets(12, 0, 4, 0);
        form.add(Ui.label("Server address", Font.BOLD, 14), c);
        c.insets = new Insets(2, 0, 2, 0);
        form.add(url, c);
        form.add(Ui.muted("The Spring Boot server prints its port when it starts (default 8080)."), c);
        JButton test = Ui.button("Test connection", Ui.Kind.NORMAL);
        test.addActionListener(e -> test());
        JPanel testRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 6));
        testRow.setOpaque(false);
        testRow.add(test);
        form.add(testRow, c);
        status.setFont(Theme.font(Font.BOLD, 13));
        form.add(status, c);
        c.insets = new Insets(12, 0, 2, 0);
        form.add(Ui.muted("Settings file: " + Settings.file()), c);

        JButton cancel = Ui.button("Cancel", Ui.Kind.NORMAL);
        JButton save = Ui.button("Save", Ui.Kind.PRIMARY);
        cancel.addActionListener(e -> dispose());
        save.addActionListener(e -> save());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        buttons.add(cancel);
        buttons.add(save);

        JPanel root = new JPanel(new BorderLayout());
        root.add(Ui.header("Maintenance", "Till settings"), BorderLayout.NORTH);
        root.add(form, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);
        Ui.bindKey(getRootPane(), "ESCAPE", this::dispose);
        pack();
        setLocationRelativeTo(owner);
    }

    private void test() {
        try {
            StoreInfo info = new RestBackend(url.getText().trim()).store();
            status.setForeground(Theme.GOOD);
            status.setText("Connected: " + info.name());
        } catch (BackendException e) {
            status.setForeground(Theme.BAD);
            status.setText("<html>" + e.getMessage() + "</html>");
        }
        pack();
    }

    private void save() {
        Settings s = ctx.settings();
        s.setMode(demo.isSelected() ? "demo" : "server");
        s.setServerUrl(url.getText().trim());
        try {
            s.save();
        } catch (IOException e) {
            Ui.error(this, "Couldn't save settings: " + e.getMessage());
        }
        ctx.connect();
        changed = true;
        dispose();
    }

    public boolean changed() {
        return changed;
    }
}
