package mobile.runtime.device;

import mobile.runtime.config.TestConfig.DeviceSettings;
import mobile.runtime.device.ios.IosSimulatorManager;
import mobile.runtime.execution.RuntimeDevice;

/**
 * Manager for handling iOS local devices (simulators).
 */
public class IosLocalDeviceManager implements LocalDeviceManager {
    private final IosSimulatorManager simulatorManager;

    /**
     * Constructs an IosLocalDeviceManager.
     *
     * @param simulatorManager the manager responsible for simulator lifecycle
     */
    public IosLocalDeviceManager(IosSimulatorManager simulatorManager) {
        this.simulatorManager = simulatorManager;
    }

    /**
     * Checks if this manager supports the given device settings.
     *
     * @param device the device settings to check
     * @return true if the platform is iOS
     */
    @Override
    public boolean supports(DeviceSettings device) {
        return device.isIos();
    }

    /**
     * Ensures an iOS device is ready for testing.
     *
     * @param device the desired device settings
     * @return a StartedLocalDevice representing the ready simulator
     */
    @Override
    public StartedLocalDevice ensureReady(DeviceSettings device) {
        IosSimulatorManager.StartedDevice startedDevice = simulatorManager.ensureReady(device);
        return new StartedLocalDevice(startedDevice.process(), startedDevice.managedByFramework());
    }

    /**
     * Stops the specified iOS device.
     *
     * @param device the device to stop
     */
    @Override
    public void stop(RuntimeDevice device) {
        simulatorManager.stop(device);
    }
}
