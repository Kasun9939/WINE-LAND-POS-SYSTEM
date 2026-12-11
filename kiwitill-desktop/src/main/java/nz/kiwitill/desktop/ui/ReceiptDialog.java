package nz.kiwitill.desktop.ui;

import nz.kiwitill.desktop.model.Models.Receipt;
import nz.kiwitill.desktop.util.ReceiptFormatter;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.print.PrinterException;

/** Shows a receipt as it would come out of the receipt printer, with Print and Copy. */
public class ReceiptDialog extends JDialog {

    public ReceiptDialog(Window owner, Receipt r) {
        this(owner, r.isRefund() ? "Refund " + r.receiptNo() : "Receipt " + r.receiptNo(), ReceiptFormatter.receipt(r),
                r.isRefund() ? "Done" : "New sale");
    }

    public ReceiptDialog(Window owner, String title, String text, String doneLabel) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        JTextArea paper = new JTextArea(text);
        paper.setEditable(false);
        paper.setFont(new Font(Theme.MONO, Font.PLAIN, 14));
        paper.setForeground(Theme.INK);
        paper.setBackground(Color.WHITE);
        paper.setBorder(BorderFactory.createEmptyBorder(14, 16, 18, 16));
        paper.setColumns(ReceiptFormatter.WIDTH);

        JScrollPane scroll = new JScrollPane(paper);
        scroll.setBorder(BorderFactory.createLineBorder(new Color(0xC9D0D3)));
        JPanel desk = new JPanel(new BorderLayout());
        desk.setBackground(new Color(0xDDE3E6));
        desk.setBorder(BorderFactory.createEmptyBorder(16, 28, 16, 28));
        desk.add(scroll, BorderLayout.CENTER);

        JButton print = Ui.button("Print", Ui.Kind.NORMAL);
        JButton copy = Ui.button("Copy", Ui.Kind.NORMAL);
        JButton done = Ui.button(doneLabel, Ui.Kind.PRIMARY);
        print.addActionListener(e -> {
            try {
                paper.print();
            } catch (PrinterException ex) {
                Ui.error(this, "Printing failed: " + ex.getMessage());
            }
        });
        copy.addActionListener(e -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null));
        done.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        buttons.add(print);
        buttons.add(copy);
        buttons.add(done);

        JPanel root = new JPanel(new BorderLayout());
        root.add(desk, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(done);
        Ui.bindKey(getRootPane(), "ESCAPE", this::dispose);
        pack();
        setSize(getWidth(), Math.min(getHeight(), 760));
        setLocationRelativeTo(owner);
    }
}
