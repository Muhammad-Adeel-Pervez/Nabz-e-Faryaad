package nabz.exception;

/** Thrown when something goes wrong while reading or writing the database. */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
