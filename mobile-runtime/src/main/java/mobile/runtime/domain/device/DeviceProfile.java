package mobile.runtime.domain.device;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Represents a profile for a mobile device (Android or iOS), containing
 * configuration for the platform, mode, UDID, and app-related settings.
 */
public final class DeviceProfile {
    private final String id;
    private final String name;
    private final MobilePlatform platform;
    private final DeviceMode mode;
    private final String udid;
    private final String platformVersion;
    private final String avdName;
    private final String app;
    private final String appPackage;
    private final String appActivity;
    private final String bundleId;
    private final int systemPort;
    private final int wdaLocalPort;
    private final Map<String, Object> capabilities;

    /**
     * Private constructor for DeviceProfile, used by the Builder.
     */
    private DeviceProfile(Builder builder) {
        this.id = normalizeId(firstNonBlank(builder.id, builder.name, "device"));
        this.name = firstNonBlank(builder.name, this.id);
        this.platform = builder.platform == null ? MobilePlatform.ANDROID : builder.platform;
        this.mode = builder.mode == null ? DeviceMode.defaultFor(this.platform) : builder.mode;
        this.udid = clean(builder.udid);
        this.platformVersion = clean(builder.platformVersion);
        this.avdName = firstNonBlank(builder.avdName, this.name);
        this.app = clean(builder.app);
        this.appPackage = clean(builder.appPackage);
        this.appActivity = clean(builder.appActivity);
        this.bundleId = clean(builder.bundleId);
        this.systemPort = builder.systemPort;
        this.wdaLocalPort = builder.wdaLocalPort;
        this.capabilities = Collections.unmodifiableMap(new LinkedHashMap<>(builder.capabilities));
    }

    /**
     * Creates a new Builder for DeviceProfile.
     *
     * @return a new Builder instance
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * @return the unique identifier of the device profile
     */
    public String id() {
        return id;
    }

    /**
     * @return the display name of the device
     */
    public String name() {
        return name;
    }

    /**
     * @return the mobile platform (ANDROID or IOS)
     */
    public MobilePlatform platformType() {
        return platform;
    }

    /**
     * @return the platform name as a string
     */
    public String platform() {
        return platform.value();
    }

    /**
     * @return the device mode (EMULATOR, SIMULATOR, or REAL)
     */
    public DeviceMode modeType() {
        return mode;
    }

    /**
     * @return the mode name as a string
     */
    public String mode() {
        return mode.value();
    }

    /**
     * @return the unique device identifier
     */
    public String udid() {
        return udid;
    }

    /**
     * @return the platform version (e.g., "11.0", "14.5")
     */
    public String platformVersion() {
        return platformVersion;
    }

    /**
     * @return the name of the AVD (for Android emulators)
     */
    public String avdName() {
        return avdName;
    }

    /**
     * @return the path or URL to the app binary
     */
    public String app() {
        return app;
    }

    /**
     * @return the Android app package name
     */
    public String appPackage() {
        return appPackage;
    }

    /**
     * @return the Android app activity name
     */
    public String appActivity() {
        return appActivity;
    }

    /**
     * @return the iOS bundle identifier
     */
    public String bundleId() {
        return bundleId;
    }

    /**
     * @return the system port (e.g., for UiAutomator2)
     */
    public int systemPort() {
        return systemPort;
    }

    /**
     * @return the WebDriverAgent local port (for iOS)
     */
    public int wdaLocalPort() {
        return wdaLocalPort;
    }

    /**
     * @return an unmodifiable map of Appium capabilities
     */
    public Map<String, Object> capabilities() {
        return capabilities;
    }

    /**
     * @return true if the platform is Android
     */
    public boolean isAndroid() {
        return platform.isAndroid();
    }

    /**
     * @return true if the platform is iOS
     */
    public boolean isIos() {
        return platform.isIos();
    }

    /**
     * @return true if the mode is Emulator
     */
    public boolean isEmulator() {
        return mode.isEmulator();
    }

    /**
     * @return true if the mode is Simulator
     */
    public boolean isSimulator() {
        return mode.isSimulator();
    }

    @Override
    public String toString() {
        return name + " [" + platform() + "/" + mode() + "]";
    }

    private static String firstNonBlank(String first, String second) {
        return firstNonBlank(first, second, "");
    }

    private static String firstNonBlank(String first, String second, String fallback) {
        if (first != null && !first.isBlank()) {
            return first.trim();
        }
        if (second != null && !second.isBlank()) {
            return second.trim();
        }
        return fallback;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static String normalizeId(String value) {
        return clean(value).replaceAll("\\s+", "_");
    }

    /**
     * A builder for creating {@link DeviceProfile} instances.
     */
    public static final class Builder {
        private String id;
        private String name;
        private MobilePlatform platform;
        private DeviceMode mode;
        private String udid;
        private String platformVersion;
        private String avdName;
        private String app;
        private String appPackage;
        private String appActivity;
        private String bundleId;
        private int systemPort;
        private int wdaLocalPort;
        private Map<String, Object> capabilities = Map.of();

        private Builder() {
        }

        /**
         * Sets the unique identifier for the device profile.
         *
         * @param id the profile ID
         * @return this builder
         */
        public Builder id(String id) {
            this.id = id;
            return this;
        }

        /**
         * Sets the display name of the device.
         *
         * @param name the device name
         * @return this builder
         */
        public Builder name(String name) {
            this.name = name;
            return this;
        }

        /**
         * Sets the platform by its name.
         *
         * @param platform the platform name
         * @return this builder
         */
        public Builder platform(String platform) {
            this.platform = MobilePlatform.from(platform);
            return this;
        }

        /**
         * Sets the mobile platform.
         *
         * @param platform the mobile platform
         * @return this builder
         */
        public Builder platform(MobilePlatform platform) {
            this.platform = platform;
            return this;
        }

        /**
         * Sets the device mode by its name.
         *
         * @param mode the mode name
         * @return this builder
         */
        public Builder mode(String mode) {
            if (mode == null || mode.isBlank()) {
                this.mode = null;
                return this;
            }
            MobilePlatform selectedPlatform = platform == null ? MobilePlatform.ANDROID : platform;
            this.mode = DeviceMode.from(mode, selectedPlatform);
            return this;
        }

        /**
         * Sets the device mode.
         *
         * @param mode the device mode
         * @return this builder
         */
        public Builder mode(DeviceMode mode) {
            this.mode = mode;
            return this;
        }

        /**
         * Sets the unique device identifier.
         *
         * @param udid the device UDID
         * @return this builder
         */
        public Builder udid(String udid) {
            this.udid = udid;
            return this;
        }

        /**
         * Sets the platform version.
         *
         * @param platformVersion the platform version
         * @return this builder
         */
        public Builder platformVersion(String platformVersion) {
            this.platformVersion = platformVersion;
            return this;
        }

        /**
         * Sets the AVD name for Android emulators.
         *
         * @param avdName the AVD name
         * @return this builder
         */
        public Builder avdName(String avdName) {
            this.avdName = avdName;
            return this;
        }

        /**
         * Sets the path or URL to the app binary.
         *
         * @param app the app path or URL
         * @return this builder
         */
        public Builder app(String app) {
            this.app = app;
            return this;
        }

        /**
         * Sets the Android app package.
         *
         * @param appPackage the package name
         * @return this builder
         */
        public Builder appPackage(String appPackage) {
            this.appPackage = appPackage;
            return this;
        }

        /**
         * Sets the Android app activity.
         *
         * @param appActivity the activity name
         * @return this builder
         */
        public Builder appActivity(String appActivity) {
            this.appActivity = appActivity;
            return this;
        }

        /**
         * Sets the iOS bundle identifier.
         *
         * @param bundleId the bundle ID
         * @return this builder
         */
        public Builder bundleId(String bundleId) {
            this.bundleId = bundleId;
            return this;
        }

        /**
         * Sets the system port.
         *
         * @param systemPort the system port
         * @return this builder
         */
        public Builder systemPort(int systemPort) {
            this.systemPort = systemPort;
            return this;
        }

        /**
         * Sets the WebDriverAgent local port.
         *
         * @param wdaLocalPort the WDA port
         * @return this builder
         */
        public Builder wdaLocalPort(int wdaLocalPort) {
            this.wdaLocalPort = wdaLocalPort;
            return this;
        }

        /**
         * Sets the Appium capabilities.
         *
         * @param capabilities a map of capabilities
         * @return this builder
         */
        public Builder capabilities(Map<String, Object> capabilities) {
            this.capabilities = capabilities == null ? Map.of() : capabilities;
            return this;
        }

        /**
         * Builds a new {@link DeviceProfile} instance.
         *
         * @return a new DeviceProfile
         */
        public DeviceProfile build() {
            return new DeviceProfile(this);
        }
    }
}
