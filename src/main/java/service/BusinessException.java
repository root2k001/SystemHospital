package service;

/**
 * User-facing business rule failure with an HTTP status.
 * Messages are safe to return to the client.
 */
public class BusinessException extends Exception {
    private static final long serialVersionUID = 1L;

    private final int httpStatus;

    public BusinessException(int httpStatus, String message) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
