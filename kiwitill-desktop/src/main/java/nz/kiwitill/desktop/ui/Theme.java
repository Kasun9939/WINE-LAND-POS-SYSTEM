package nz.kiwitill.desktop.ui;

import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;

/** Colours and fonts used across the app, in one place. */
public final class Theme {

    public static final Color TEAL = new Color(0x0B5D63);
    public static final Color TEAL_DARK = new Color(0x08464B);
    public static final Color TEAL_SOFT = new Color(0xE3F0F0);
    public static final Color INK = new Color(0x14161A);
    public static final Color MUTED = new Color(0x5A6168);
    public static final Color BG = new Color(0xEEF1F2);
    public static final Color PANEL = Color.WHITE;
    public static final Color RULE = new Color(0xD9DEE1);
    public static final Color WARN = new Color(0xFFD84A);
    public static final Color WARN_SOFT = new Color(0xFFF4C7);
    public static final Color BAD = new Color(0xB3261E);
    public static final Color GOOD = new Color(0x1E7A4C);

    public static final String SANS = "SansSerif";
    public static final String MONO = "Monospaced";

    private Theme() {
    }

    public static Font font(int style, int size) {
        return new Font(SANS, style, size);
    }

    /** Nimbus look and feel, tinted teal. Works the same on Windows, macOS and Linux. */
    public static void install() {
        try {
            UIManager.put("control", BG);
            UIManager.put("nimbusBase", new Color(0x3A6E73));
            UIManager.put("nimbusBlueGrey", new Color(0xB8C4C8));
            UIManager.put("nimbusFocus", TEAL);
            UIManager.put("nimbusSelectionBackground", TEAL);
            UIManager.put("nimbusSelectedText", Color.WHITE);
            UIManager.put("textHighlight", TEAL);
            UIManager.put("Table.alternateRowColor", new Color(0xF6F8F9));
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception ignored) {
            // fall back to the default look and feel
        }
        UIManager.put("defaultFont", font(Font.PLAIN, 14));
    }
}
