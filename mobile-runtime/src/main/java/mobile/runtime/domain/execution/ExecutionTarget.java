package mobile.runtime.domain.execution;

import java.util.Locale;

/**
 * Defines where the mobile tests should be executed.
 */
public enum ExecutionTarget {
    LOCAL("local"),
    BROWSERSTACK("browserstack");

    private final String value;

    ExecutionTarget(String value) {
        this.value = value;
    }

    /**
     * Creates an ExecutionTarget from a string value.
     *
     * @param value the string value (e.g., "local", "browserstack")
     * @return the corresponding ExecutionTarget, defaulting to LOCAL if null or blank
     * @throws IllegalArgumentException if the value is unsupported
     */
    public static ExecutionTarget from(String value) {
        String normalized = value == null || value.isBlank()
                ? LOCAL.value
                : value.trim().toLowerCase(Locale.ROOT);
        for (ExecutionTarget target : values()) {
            if (target.value.equals(normalized)) {
                return target;
            }
        }
        throw new IllegalArgumentException("Unsupported test target: " + value);
    }

    /**
     * @return the string representation of the execution target
     */
    public String value() {
        return value;
    }

    /**
     * @return true if the target is local execution
     */
    public boolean isLocal() {
        return this == LOCAL;
    }

    /**
     * @return true if the target is BrowserStack execution
     */
    public boolean isBrowserStack() {
        return this == BROWSERSTACK;
    }
}
