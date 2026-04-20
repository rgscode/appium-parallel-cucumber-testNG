package mobile.runtime.device.ios;

import mobile.runtime.config.TestConfig;
import mobile.runtime.config.TestConfig.DeviceSettings;
import mobile.runtime.execution.RuntimeDevice;
import mobile.runtime.port.CommandExecutor;
import mobile.runtime.shell.CommandResult;
import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Manages the lifecycle of iOS simulators, including checking readiness,
 * booting simulators, and shutting them down.
 */
public class IosSimulatorManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(IosSimulatorManager.class);

    private static final Pattern DEVICE_LINE = Pattern.compile("^\\s{4}(.+?) \\(([A-F0-9-]+)\\) \\((Booted|Shutdown).*\\).*$");

    private final TestConfig config;
    private final CommandExecutor commandRunner;

    /**
     * Constructs an IosSimulatorManager.
     *
     * @param config the test configuration
     * @param commandRunner the executor for running shell commands
     */
    public IosSimulatorManager(TestConfig config, CommandExecutor commandRunner) {
        this.config = config;
        this.commandRunner = commandRunner;
    }

    /**
     * Ensures that the specified iOS simulator is ready for testing.
     * If the simulator is not booted, it will be booted if management is enabled.
     *
     * @param device the settings of the device to ensure ready
     * @return a StartedDevice object representing the state of the device
     * @throws IllegalArgumentException if the device is not an iOS device
     * @throws IllegalStateException if the device is not ready and cannot be started, or if not running on macOS
     */
    public StartedDevice ensureReady(DeviceSettings device) {
        if (!device.isIos()) {
            throw new IllegalArgumentException("Device is not iOS: " + device);
        }
        requireMacOs();

        String udid = resolveUdid(device);
        if (isBooted(udid)) {
            LOGGER.info("iOS simulator '{}' is already booted", device.name());
            return new StartedDevice(null, false);
        }
        if (!config.orchestration().manageDevices()) {
            LOGGER.error("iOS simulator '{}' is not ready and device management is disabled", device.name());
            throw new IllegalStateException("iOS simulator is not ready and orchestration.manageDevices is false: "
                    + device);
        }

        LOGGER.info("Booting iOS simulator '{}' ({})", device.name(), udid);
        CommandResult boot = commandRunner.run(List.of("xcrun", "simctl", "boot", udid), Duration.ofSeconds(30));
        if (!boot.isSuccess() && !boot.output().contains("Booted")) {
            LOGGER.error("Could not boot iOS simulator '{}': {}", device.name(), boot.output());
            throw new IllegalStateException("Could not boot iOS simulator " + device.name() + ": " + boot.output());
        }
        CommandResult bootStatus = commandRunner.run(
                List.of("xcrun", "simctl", "bootstatus", udid, "-b"),
                config.orchestration().startupTimeout()
        );
        if (!bootStatus.isSuccess()) {
            LOGGER.error("Timed out waiting for iOS simulator '{}': {}", device.name(), bootStatus.output());
            throw new IllegalStateException("Timed out waiting for iOS simulator boot: " + bootStatus.output());
        }
        LOGGER.info("iOS simulator '{}' is ready", device.name());
        return new StartedDevice(null, true);
    }

    /**
     * Stops the specified iOS simulator if it was managed by the framework.
     *
     * @param device the runtime device to stop
     */
    public void stop(RuntimeDevice device) {
        if (device.deviceManagedByFramework() || !config.orchestration().shutdownAfterRun()) {
            LOGGER.debug("Skipping iOS simulator stop for device '{}'", device.settings().id());
            return;
        }
        String udid = resolveUdid(device.settings());
        LOGGER.info("Stopping iOS simulator '{}' ({})", device.settings().name(), udid);
        commandRunner.run(List.of("xcrun", "simctl", "shutdown", udid), Duration.ofSeconds(30));
    }

    /**
     * Resolves the UDID of an iOS simulator based on its name.
     * If the simulator is not found, it attempts to create it if configured to do so.
     *
     * @param device the device settings
     * @return the UDID of the simulator
     * @throws IllegalStateException if the simulator is not found and cannot be created
     */
    private String resolveUdid(DeviceSettings device) {
        if (!device.udid().isBlank()) {
            return device.udid();
        }
        CommandResult result = commandRunner.run(List.of("xcrun", "simctl", "list", "devices"),
                Duration.ofSeconds(30));
        Matcher matcher = DEVICE_LINE.matcher("");
        for (String line : result.output().split("\\R")) {
            matcher.reset(line);
            if (matcher.matches() && matcher.group(1).equals(device.name())) {
                return matcher.group(2);
            }
        }
        if (!config.ios().createSimulatorIfMissing()) {
            LOGGER.error("iOS simulator '{}' was not found and automatic creation is disabled", device.name());
            throw new IllegalStateException("iOS simulator not found and ios.createSimulatorIfMissing is false: "
                    + device.name());
        }
        if (config.ios().runtime().isBlank()) {
            LOGGER.error("ios.runtime is required to create simulator '{}'", device.name());
            throw new IllegalStateException("ios.runtime is required to create simulator: " + device.name());
        }
        LOGGER.info("Creating iOS simulator '{}'", device.name());
        CommandResult create = commandRunner.run(
                List.of("xcrun", "simctl", "create", device.name(), config.ios().deviceType(), config.ios().runtime()),
                Duration.ofSeconds(60)
        );
        if (!create.isSuccess()) {
            LOGGER.error("Could not create iOS simulator '{}': {}", device.name(), create.output());
            throw new IllegalStateException("Could not create iOS simulator " + device.name() + ": "
                    + create.output());
        }
        return create.output().trim();
    }

    /**
     * Checks if an iOS simulator with the given UDID is currently booted.
     *
     * @param udid the UDID of the simulator
     * @return true if booted, false otherwise
     */
    private boolean isBooted(String udid) {
        CommandResult result = commandRunner.run(List.of("xcrun", "simctl", "list", "devices", "booted"),
                Duration.ofSeconds(30));
        return result.output().contains("(" + udid + ")");
    }

    private void requireMacOs() {
        String os = System.getProperty("os.name").toLowerCase();
        if (!os.contains("mac")) {
            throw new IllegalStateException("iOS local orchestration requires macOS and Xcode");
        }
    }

    /**
     * Represents a started iOS simulator and its management state.
     *
     * @param process the process of the simulator (always null for simulators)
     * @param managedByFramework true if the device lifecycle is managed by this framework
     */
    public record StartedDevice(Process process, boolean managedByFramework) {
    }
}
