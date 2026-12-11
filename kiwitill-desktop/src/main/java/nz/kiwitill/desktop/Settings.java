package nz.kiwitill.desktop;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Till settings, saved in your home folder: ~/.kiwitill/desktop.properties
 * <pre>
 * mode=server            (or demo)
 * serverUrl=http://localhost:8080
 * </pre>
 */
public class Settings {

    private static final Path FILE = Path.of(System.getProperty("user.home"), ".kiwitill", "desktop.properties");

    private String mode = "server";
    private String serverUrl = "http://localhost:8080";

    public static Settings load() {
        Settings s = new Settings();
        if (Files.exists(FILE)) {
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(FILE)) {
                p.load(in);
                s.mode = p.getProperty("mode", s.mode);
                s.serverUrl = p.getProperty("serverUrl", s.serverUrl);
            } catch (IOException ignored) {
                // keep the defaults
            }
        }
        return s;
    }

    public void save() throws IOException {
        Files.createDirectories(FILE.getParent());
        Properties p = new Properties();
        p.setProperty("mode", mode);
        p.setProperty("serverUrl", serverUrl);
        try (OutputStream out = Files.newOutputStream(FILE)) {
            p.store(out, "Wine Land desktop settings");
        }
    }

    public boolean isDemo() { return "demo".equalsIgnoreCase(mode); }
    public String mode() { return mode; }
    public String serverUrl() { return serverUrl; }
    public void setMode(String mode) { this.mode = mode; }
    public void setServerUrl(String serverUrl) { this.serverUrl = serverUrl; }
    public static Path file() { return FILE; }
}
