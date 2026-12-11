package nz.kiwitill.desktop.backend;

/** A problem the cashier should see: no ID check, wrong PIN, server not running... */
public class BackendException extends RuntimeException {

    public BackendException(String message) {
        super(message);
    }
}
