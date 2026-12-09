package nabz.exception;

/** Thrown when the user gives wrong or missing input (the UI shows the message). */
public class ValidationException extends RuntimeException {
    public ValidationException(String message) {
        super(message);
    }
}
