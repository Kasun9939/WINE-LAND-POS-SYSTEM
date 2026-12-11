package nz.kiwitill.desktop;

import nz.kiwitill.desktop.backend.BackendException;
import nz.kiwitill.desktop.model.Models.Staff;
import nz.kiwitill.desktop.ui.CommandCentre;
import nz.kiwitill.desktop.ui.LoginDialog;
import nz.kiwitill.desktop.ui.Theme;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.util.Arrays;

/**
 * Wine Land desktop till - start here.
 *
 *   java -jar kiwitill-desktop.jar           uses the server in ~/.kiwitill/desktop.properties
 *   java -jar kiwitill-desktop.jar --demo    runs offline with sample data
 */
public class KiwiTillDesktop {

    public static void main(String[] args) {
        boolean forceDemo = Arrays.asList(args).contains("--demo");
        SwingUtilities.invokeLater(() -> start(forceDemo));
    }

    private static void start(boolean forceDemo) {
        Theme.install();
        Settings settings = Settings.load();
        if (forceDemo) settings.setMode("demo");
        AppContext ctx = new AppContext(settings);

        // Check the server is there before anyone logs in
        if (!ctx.isDemo()) {
            try {
                ctx.store();
            } catch (BackendException e) {
                int choice = JOptionPane.showConfirmDialog(null,
                        e.getMessage() + "\n\nStart in Demo mode (sample data, nothing saved) instead?",
                        "Wine Land - server not found", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (choice != JOptionPane.YES_OPTION) System.exit(0);
                ctx.useDemoForThisSession();
            }
        }

        Staff user = LoginDialog.ask(null, ctx);
        if (user == null) System.exit(0);
        ctx.setUser(user);
        new CommandCentre(ctx).setVisible(true);
    }
}
