package mobile.runtime.device;

import mobile.runtime.config.TestConfig.DeviceSettings;
import mobile.runtime.execution.RuntimeDevice;

/**
 * Interface for managing the lifecycle of local mobile devices (simulators/emulators).
 */
public interface LocalDeviceManager {

    /**
     * Checks if this manager can handle the specified device settings.
     *
     * @param device the device settings
     * @return true if supported, false otherwise
     */
    boolean supports(DeviceSettings device);

    /**
     * Ensures that a device matching the settings is ready for test execution.
     * This may involve starting the device and installing applications.
     *
     * @param device the requested device settings
     * @return a descriptor of the started device
     */
    StartedLocalDevice ensureReady(DeviceSettings device);

    /**
     * Stops the specified device.
     *
     * @param device the device to stop
     */
    void stop(RuntimeDevice device);
}
