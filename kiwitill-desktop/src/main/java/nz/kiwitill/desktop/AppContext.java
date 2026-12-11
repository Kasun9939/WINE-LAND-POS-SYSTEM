package nz.kiwitill.desktop;

import nz.kiwitill.desktop.backend.DemoBackend;
import nz.kiwitill.desktop.backend.PosBackend;
import nz.kiwitill.desktop.backend.RestBackend;
import nz.kiwitill.desktop.model.Models.Staff;
import nz.kiwitill.desktop.model.Models.StoreInfo;

import java.util.List;

/** Shared state for the running app: which backend we talk to, who is logged in, store details. */
public class AppContext {

    /**
     * Till staff. Sample logins for the portfolio version; a real system would keep staff
     * in the server database with hashed PINs.
     */
    public static final List<Staff> STAFF = List.of(
            new Staff("Sam", "CASHIER", "1111"),
            new Staff("Priya", "MANAGER", "1234"),
     new Staff("Kasun", "Store Manager", "0000")
    );

    private final Settings settings;
    private PosBackend backend;
    private Staff user;
    private StoreInfo store;

    public AppContext(Settings settings) {
        this.settings = settings;
        connect();
    }

    /** Build the backend from the saved settings. */
    public void connect() {
        backend = settings.isDemo() ? new DemoBackend() : new RestBackend(settings.serverUrl());
        store = null;
    }

    /** Switch to the offline demo for this session only (settings are not changed). */
    public void useDemoForThisSession() {
        backend = new DemoBackend();
        store = null;
    }

    public boolean isDemo() {
        return backend instanceof DemoBackend;
    }

    /** Store details, fetched once from the backend. May throw BackendException. */
    public StoreInfo store() {
        if (store == null) store = backend.store();
        return store;
    }

    public PosBackend backend() { return backend; }
    public Settings settings() { return settings; }
    public Staff user() { return user; }
    public void setUser(Staff user) { this.user = user; }

    /** True if the PIN belongs to any manager. */
    public static boolean isManagerPin(String pin) {
        return STAFF.stream().anyMatch(s -> s.isManager() && s.pin().equals(pin));
    }
}
