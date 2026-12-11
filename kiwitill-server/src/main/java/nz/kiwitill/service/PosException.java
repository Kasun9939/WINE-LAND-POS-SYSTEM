package nz.kiwitill.service;

import org.springframework.http.HttpStatus;

/** A business rule was broken (no ID check, not enough stock, wrong PIN...). */
public class PosException extends RuntimeException {

    private final HttpStatus status;

    public PosException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public static PosException badRequest(String message) {
        return new PosException(HttpStatus.BAD_REQUEST, message);
    }

    public static PosException notFound(String message) {
        return new PosException(HttpStatus.NOT_FOUND, message);
    }

    public HttpStatus getStatus() {
        return status;
    }
}
