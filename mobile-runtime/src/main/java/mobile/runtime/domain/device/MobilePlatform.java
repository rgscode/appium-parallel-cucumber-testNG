package mobile.runtime.domain.device;

import java.util.Locale;

/**
 * Supported mobile platforms for testing.
 */
public enum MobilePlatform {
    ANDROID("android"),
    IOS("ios");

    private final String value;

    MobilePlatform(String value) {
        this.value = value;
    }

    /**
     * Creates a MobilePlatform from a string value.
     *
     * @param value the string value (e.g., "android", "ios")
     * @return the corresponding MobilePlatform, defaulting to ANDROID if null or blank
     * @throws IllegalArgumentException if the platform is unsupported
     */
    public static MobilePlatform from(String value) {
        String normalized = normalize(value);
        for (MobilePlatform platform : values()) {
            if (platform.value.equals(normalized)) {
                return platform;
            }
        }
        throw new IllegalArgumentException("Unsupported mobile platform: " + value);
    }

    /**
     * @return the string representation of the mobile platform
     */
    public String value() {
        return value;
    }

    /**
     * @return true if the platform is Android
     */
    public boolean isAndroid() {
        return this == ANDROID;
    }

    /**
     * @return true if the platform is iOS
     */
    public boolean isIos() {
        return this == IOS;
    }

    /**
     * Normalizes the platform string value.
     *
     * @param value the raw platform string
     * @return normalized lowercase string, defaults to "android" if null/blank
     */
    private static String normalize(String value) {
        return value == null || value.isBlank()
                ? ANDROID.value
                : value.trim().toLowerCase(Locale.ROOT);
    }
}
