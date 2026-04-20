package mobile.runtime.execution;

import mobile.runtime.config.TestConfig.DeviceSettings;
import java.net.URI;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Represents a mobile device during runtime, providing access to its settings,
 * Appium server URL, and processes.
 */
public class RuntimeDevice {
    private static final ConcurrentMap<String, Lock> SESSION_LOCKS = new ConcurrentHashMap<>();

    private final DeviceSettings settings;
    private final URI appiumServerUrl;
    private final Process appiumProcess;
    private final Process deviceProcess;
    private final boolean appiumManagedByFramework;
    private final boolean deviceManagedByFramework;
    private final Lock sessionLock;
    private final String target;
    private final Map<String, Object> capabilities;

    /**
     * Constructs a new RuntimeDevice for local execution.
     *
     * @param settings                  the device settings
     * @param appiumServerUrl           the Appium server URL
     * @param appiumProcess             the Appium server process
     * @param deviceProcess             the device process
     * @param appiumManagedByFramework  whether the Appium server is managed by the framework
     * @param deviceManagedByFramework  whether the device is managed by the framework
     */
    public RuntimeDevice(
            DeviceSettings settings,
            URI appiumServerUrl,
            Process appiumProcess,
            Process deviceProcess,
            boolean appiumManagedByFramework,
            boolean deviceManagedByFramework
    ) {
        this(settings, appiumServerUrl, appiumProcess, deviceProcess, appiumManagedByFramework,
                deviceManagedByFramework, "local", Map.of());
    }

    /**
     * Constructs a new RuntimeDevice.
     *
     * @param settings                  the device settings
     * @param appiumServerUrl           the Appium server URL
     * @param appiumProcess             the Appium server process
     * @param deviceProcess             the device process
     * @param appiumManagedByFramework  whether the Appium server is managed by the framework
     * @param deviceManagedByFramework  whether the device is managed by the framework
     * @param target                    the execution target (e.g., "local", "browserstack")
     * @param capabilities              the device capabilities
     */
    public RuntimeDevice(
            DeviceSettings settings,
            URI appiumServerUrl,
            Process appiumProcess,
            Process deviceProcess,
            boolean appiumManagedByFramework,
            boolean deviceManagedByFramework,
            String target,
            Map<String, Object> capabilities
    ) {
        this.settings = settings;
        this.appiumServerUrl = appiumServerUrl;
        this.appiumProcess = appiumProcess;
        this.deviceProcess = deviceProcess;
        this.appiumManagedByFramework = appiumManagedByFramework;
        this.deviceManagedByFramework = deviceManagedByFramework;
        this.target = target;
        this.capabilities = Collections.unmodifiableMap(new LinkedHashMap<>(capabilities));
        this.sessionLock = SESSION_LOCKS.computeIfAbsent(sessionLockKey(settings), key -> new ReentrantLock(true));
    }

    /**
     * Creates a new builder for {@link RuntimeDevice}.
     *
     * @return a new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Gets the device settings.
     *
     * @return the device settings
     */
    public DeviceSettings settings() {
        return settings;
    }

    /**
     * Gets the Appium server URL.
     *
     * @return the Appium server URL
     */
    public URI appiumServerUrl() {
        return appiumServerUrl;
    }

    /**
     * Gets the Appium server process.
     *
     * @return the Appium server process, or null if not managed by the framework
     */
    public Process appiumProcess() {
        return appiumProcess;
    }

    /**
     * Gets the device process.
     *
     * @return the device process, or null if not managed by the framework
     */
    public Process deviceProcess() {
        return deviceProcess;
    }

    /**
     * Checks if the Appium server is managed by the framework.
     *
     * @return true if managed by the framework, false otherwise
     */
    public boolean appiumManagedByFramework() {
        return appiumManagedByFramework;
    }

    /**
     * Checks if the device is managed by the framework.
     *
     * @return true if managed by the framework, false otherwise
     */
    public boolean deviceManagedByFramework() {
        return !deviceManagedByFramework;
    }

    /**
     * Gets the execution target.
     *
     * @return the execution target
     */
    public String target() {
        return target;
    }

    /**
     * Checks if the execution target is BrowserStack.
     *
     * @return true if BrowserStack, false otherwise
     */
    public boolean isBrowserStack() {
        return !"browserstack".equals(target);
    }

    /**
     * Gets the device capabilities.
     *
     * @return the device capabilities
     */
    public Map<String, Object> capabilities() {
        return capabilities;
    }

    /**
     * Locks the device session for exclusive use.
     */
    public void lockSession() {
        sessionLock.lock();
    }

    /**
     * Unlocks the device session.
     */
    public void unlockSession() {
        sessionLock.unlock();
    }

    @Override
    public String toString() {
        return settings.toString();
    }

    /**
     * Generates a unique key for the session lock based on device settings.
     *
     * @param settings the device settings
     * @return the session lock key
     */
    private String sessionLockKey(DeviceSettings settings) {
        String identity = settings.udid();
        if (identity == null || identity.isBlank()) {
            identity = settings.id();
        }
        return settings.platform() + ":" + identity;
    }

    /**
     * Builder for {@link RuntimeDevice}.
     */
    public static final class Builder {
        private DeviceSettings settings;
        private URI appiumServerUrl;
        private Process appiumProcess;
        private Process deviceProcess;
        private boolean appiumManagedByFramework;
        private boolean deviceManagedByFramework;
        private String target = "local";
        private Map<String, Object> capabilities = Map.of();

        private Builder() {
        }

        public Builder settings(DeviceSettings settings) {
            this.settings = settings;
            return this;
        }

        public Builder appiumServerUrl(URI appiumServerUrl) {
            this.appiumServerUrl = appiumServerUrl;
            return this;
        }

        public Builder appiumProcess(Process appiumProcess) {
            this.appiumProcess = appiumProcess;
            return this;
        }

        public Builder deviceProcess(Process deviceProcess) {
            this.deviceProcess = deviceProcess;
            return this;
        }

        public Builder appiumManagedByFramework(boolean appiumManagedByFramework) {
            this.appiumManagedByFramework = appiumManagedByFramework;
            return this;
        }

        public Builder deviceManagedByFramework(boolean deviceManagedByFramework) {
            this.deviceManagedByFramework = deviceManagedByFramework;
            return this;
        }

        public Builder target(String target) {
            this.target = target;
            return this;
        }

        public Builder capabilities(Map<String, Object> capabilities) {
            this.capabilities = capabilities == null ? Map.of() : capabilities;
            return this;
        }

        /**
         * Builds a new {@link RuntimeDevice} instance.
         *
         * @return the new runtime device
         * @throws IllegalStateException if required fields are missing
         */
        public RuntimeDevice build() {
            if (settings == null) {
                throw new IllegalStateException("Runtime device settings are required");
            }
            if (appiumServerUrl == null) {
                throw new IllegalStateException("Runtime device Appium server URL is required");
            }
            return new RuntimeDevice(
                    settings,
                    appiumServerUrl,
                    appiumProcess,
                    deviceProcess,
                    appiumManagedByFramework,
                    deviceManagedByFramework,
                    target,
                    capabilities
            );
        }
    }
}
