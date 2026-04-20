package mobile.runtime.domain.device;

import java.util.Locale;

/**
 * Represents the type of mobile device being used for testing.
 */
public enum DeviceMode {
    EMULATOR("emulator"),
    SIMULATOR("simulator"),
    REAL("real");

    private final String value;

    DeviceMode(String value) {
        this.value = value;
    }

    /**
     * Creates a DeviceMode from a string value and platform.
     *
     * @param value the string value (e.g., "emulator", "simulator", "real")
     * @param platform the mobile platform to determine the default mode if value is missing
     * @return the corresponding DeviceMode
     * @throws IllegalArgumentException if the value is unsupported
     */
    public static DeviceMode from(String value, MobilePlatform platform) {
        if (value == null || value.isBlank()) {
            return defaultFor(platform);
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        for (DeviceMode mode : values()) {
            if (mode.value.equals(normalized)) {
                return mode;
            }
        }
        throw new IllegalArgumentException("Unsupported device mode: " + value);
    }

    /**
     * Determines the default device mode for a given platform.
     *
     * @param platform the mobile platform
     * @return SIMULATOR for iOS, EMULATOR for other platforms
     */
    public static DeviceMode defaultFor(MobilePlatform platform) {
        return platform.isIos() ? SIMULATOR : EMULATOR;
    }

    /**
     * @return the string representation of the device mode
     */
    public String value() {
        return value;
    }

    /**
     * @return true if the mode is an Android emulator
     */
    public boolean isEmulator() {
        return this == EMULATOR;
    }

    /**
     * @return true if the mode is an iOS simulator
     */
    public boolean isSimulator() {
        return this == SIMULATOR;
    }
}
