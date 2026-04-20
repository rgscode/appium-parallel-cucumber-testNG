package mobile.runtime.device;

import mobile.runtime.apk.AndroidApkInstaller;
import mobile.runtime.config.TestConfig;
import mobile.runtime.config.TestConfig.DeviceSettings;
import mobile.runtime.device.android.AndroidEmulatorManager;
import mobile.runtime.execution.RuntimeDevice;

/**
 * Manager for handling Android local devices (emulators).
 */
public class AndroidLocalDeviceManager implements LocalDeviceManager {
    private final TestConfig config;
    private final AndroidEmulatorManager emulatorManager;
    private final AndroidApkInstaller apkInstaller;

    /**
     * Constructs an AndroidLocalDeviceManager.
     *
     * @param config the test configuration
     * @param emulatorManager the manager responsible for emulator lifecycle
     * @param apkInstaller the installer for Android APKs
     */
    public AndroidLocalDeviceManager(
            TestConfig config,
            AndroidEmulatorManager emulatorManager,
            AndroidApkInstaller apkInstaller
    ) {
        this.config = config;
        this.emulatorManager = emulatorManager;
        this.apkInstaller = apkInstaller;
    }

    /**
     * Checks if this manager supports the given device settings.
     *
     * @param device the device settings to check
     * @return true if the platform is Android
     */
    @Override
    public boolean supports(DeviceSettings device) {
        return device.isAndroid();
    }

    /**
     * Ensures an Android device is ready for testing.
     * Starts the emulator if needed and installs the configured APK.
     *
     * @param device the desired device settings
     * @return a StartedLocalDevice representing the ready emulator
     */
    @Override
    public StartedLocalDevice ensureReady(DeviceSettings device) {
        AndroidEmulatorManager.StartedDevice startedDevice = emulatorManager.ensureReady(device);
        apkInstaller.install(device, config.android().sdkRoot());
        return new StartedLocalDevice(startedDevice.process(), startedDevice.managedByFramework());
    }

    /**
     * Stops the specified Android device.
     *
     * @param device the device to stop
     */
    @Override
    public void stop(RuntimeDevice device) {
        emulatorManager.stop(device);
    }
}
