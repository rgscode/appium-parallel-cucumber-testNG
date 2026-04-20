package mobile.runtime.execution;

import mobile.runtime.appium.AppiumServerManager;
import mobile.runtime.appium.AppiumServerManager.StartedAppiumServer;
import mobile.runtime.appium.PortAllocator;
import mobile.runtime.apk.AndroidApkInstaller;
import mobile.runtime.apk.ApkInstallSettings;
import mobile.runtime.config.TestConfig;
import mobile.runtime.config.TestConfig.DeviceSettings;
import mobile.runtime.device.AndroidLocalDeviceManager;
import mobile.runtime.device.IosLocalDeviceManager;
import mobile.runtime.device.LocalDeviceManager;
import mobile.runtime.device.StartedLocalDevice;
import mobile.runtime.device.android.AndroidEmulatorManager;
import mobile.runtime.device.ios.IosSimulatorManager;
import mobile.runtime.preflight.PreflightChecker;
import mobile.runtime.shell.CommandRunner;
import mobile.runtime.shell.ToolResolver;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Implementation of {@link ExecutionOrchestrator} for local execution.
 * Manages local devices (Android emulators, iOS simulators) and local Appium servers.
 */
public class LocalExecutionOrchestrator implements ExecutionOrchestrator {
    private static final Logger LOGGER = LoggerFactory.getLogger(LocalExecutionOrchestrator.class);

    private final TestConfig config;
    private final AppiumServerManager appiumServerManager;
    private final PreflightChecker preflightChecker;
    private final List<LocalDeviceManager> deviceManagers;
    private final List<RuntimeDevice> runtimeDevices = new ArrayList<>();

    /**
     * Constructs a new LocalExecutionOrchestrator.
     *
     * @param config the test configuration
     */
    public LocalExecutionOrchestrator(TestConfig config) {
        this.config = config;
        CommandRunner commandRunner = new CommandRunner();
        PortAllocator portAllocator = new PortAllocator();
        ToolResolver toolResolver = new ToolResolver();
        this.preflightChecker = new PreflightChecker(config, toolResolver);
        AndroidEmulatorManager androidEmulatorManager = new AndroidEmulatorManager(config, commandRunner, toolResolver);
        IosSimulatorManager iosSimulatorManager = new IosSimulatorManager(config, commandRunner);
        this.appiumServerManager = new AppiumServerManager(config, portAllocator, toolResolver);
        AndroidApkInstaller androidApkInstaller = new AndroidApkInstaller(
                ApkInstallSettings.load(),
                commandRunner,
                toolResolver
        );
        this.deviceManagers = List.of(
                new AndroidLocalDeviceManager(config, androidEmulatorManager, androidApkInstaller),
                new IosLocalDeviceManager(iosSimulatorManager)
        );
    }

    @Override
    public synchronized List<RuntimeDevice> start() {
        if (!runtimeDevices.isEmpty()) {
            LOGGER.debug("Local runtime already started with {} device(s)", runtimeDevices.size());
            return runtimeDevices;
        }
        LOGGER.info("Running local runtime preflight checks");
        preflightChecker.validate();
        for (DeviceSettings device : config.devices()) {
            LOGGER.info("Starting local runtime device '{}'", device);
            RuntimeDevice runtimeDevice = startDevice(device);
            runtimeDevices.add(runtimeDevice);
            LOGGER.info("Device '{}' is ready at {}", device.id(), runtimeDevice.appiumServerUrl());
        }
        return Collections.unmodifiableList(runtimeDevices);
    }

    @Override
    public synchronized void stop() {
        List<RuntimeDevice> reversed = new ArrayList<>(runtimeDevices);
        Collections.reverse(reversed);
        LOGGER.info("Stopping {} local runtime device(s)", reversed.size());
        for (RuntimeDevice device : reversed) {
            appiumServerManager.stop(device);
            deviceManagerFor(device.settings()).stop(device);
        }
        runtimeDevices.clear();
    }

    /**
     * Starts a specific device and its associated Appium server.
     *
     * @param device the device settings
     * @return the started runtime device
     */
    private RuntimeDevice startDevice(DeviceSettings device) {
        StartedLocalDevice localDevice = deviceManagerFor(device).ensureReady(device);
        StartedAppiumServer appium = appiumServerManager.start(device);
        return RuntimeDevice.builder()
                .settings(device)
                .appiumServerUrl(appium.url())
                .appiumProcess(appium.process())
                .deviceProcess(localDevice.process())
                .appiumManagedByFramework(appium.managedByFramework())
                .deviceManagedByFramework(localDevice.managedByFramework())
                .build();
    }

    /**
     * Finds the appropriate device manager for the given device settings.
     *
     * @param device the device settings
     * @return the device manager
     * @throws IllegalArgumentException if no manager supports the device platform
     */
    private LocalDeviceManager deviceManagerFor(DeviceSettings device) {
        return deviceManagers.stream()
                .filter(manager -> manager.supports(device))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported platform: " + device.platform()));
    }
}
