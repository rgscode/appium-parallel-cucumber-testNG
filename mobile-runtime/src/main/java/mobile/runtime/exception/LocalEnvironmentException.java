package mobile.runtime.exception;

/**
 * Exception thrown when there is an issue with the local test environment.
 * Examples include missing SDK tools or misconfigured paths.
 */
public class LocalEnvironmentException extends RuntimeException {

    /**
     * Constructs a LocalEnvironmentException with a message.
     *
     * @param message the detail message
     */
    public LocalEnvironmentException(String message) {
        super(message, null, false, false);
    }

    /**
     * Constructs a LocalEnvironmentException with a message and cause.
     *
     * @param message the detail message
     * @param cause the underlying cause
     */
    public LocalEnvironmentException(String message, Throwable cause) {
        super(message, cause, false, false);
    }
}
