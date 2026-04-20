package mobile.runtime.device.android;

import mobile.runtime.config.TestConfig;
import mobile.runtime.config.TestConfig.DeviceSettings;
import mobile.runtime.exception.LocalEnvironmentException;
import mobile.runtime.execution.RuntimeDevice;
import mobile.runtime.port.CommandExecutor;
import mobile.runtime.shell.CommandResult;
import mobile.runtime.shell.ToolResolver;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Manages the lifecycle of Android emulators, including checking readiness,
 * starting new instances, and stopping them.
 */
public class AndroidEmulatorManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(AndroidEmulatorManager.class);

    private final TestConfig config;
    private final CommandExecutor commandRunner;
    private final ToolResolver toolResolver;

    /**
     * Constructs an AndroidEmulatorManager.
     *
     * @param config the test configuration
     * @param commandRunner the executor for running shell commands
     * @param toolResolver the resolver for locating Android SDK tools
     */
    public AndroidEmulatorManager(TestConfig config, CommandExecutor commandRunner, ToolResolver toolResolver) {
        this.config = config;
        this.commandRunner = commandRunner;
        this.toolResolver = toolResolver;
    }

    /**
     * Ensures that the specified Android device is ready for testing.
     * If the device is an emulator and not running, it will be started if management is enabled.
     *
     * @param device the settings of the device to ensure ready
     * @return a StartedDevice object representing the state of the device
     * @throws IllegalArgumentException if the device is not an Android device
     * @throws IllegalStateException if the device is not ready and cannot be started
     */
    public StartedDevice ensureReady(DeviceSettings device) {
        if (!device.isAndroid()) {
            throw new IllegalArgumentException("Device is not Android: " + device);
        }
        if (isReady(device)) {
            LOGGER.info("Android device '{}' is already ready", device.id());
            return new StartedDevice(null, false);
        }
        if (!config.orchestration().manageDevices()) {
            LOGGER.error("Android device '{}' is not ready and device management is disabled", device.id());
            throw new IllegalStateException("Android device is not ready and orchestration.manageDevices is false: "
                    + device);
        }
        if (!device.isEmulator()) {
            LOGGER.error("Android real device '{}' is not ready", device.udid());
            throw new IllegalStateException("Android real device is not ready: " + device.udid());
        }

        LOGGER.info("Ensuring Android AVD '{}' exists", device.avdName());
        ensureAvdExists(device);
        LOGGER.info("Starting Android emulator '{}' for device '{}'", device.avdName(), device.id());
        Process process = startEmulator(device);
        waitUntilReady(device, process);
        LOGGER.info("Android emulator '{}' is ready", device.id());
        return new StartedDevice(process, true);
    }

    /**
     * Stops the specified Android device if it was managed by the framework.
     *
     * @param device the runtime device to stop
     */
    public void stop(RuntimeDevice device) {
        if (device.deviceManagedByFramework() || !config.orchestration().shutdownAfterRun()) {
            LOGGER.debug("Skipping Android emulator stop for device '{}'", device.settings().id());
            return;
        }
        String udid = device.settings().udid();
        if (!udid.isBlank()) {
            LOGGER.info("Stopping Android emulator '{}'", udid);
            commandRunner.run(List.of(adb(), "-s", udid, "emu", "kill"), Duration.ofSeconds(10));
        }
        Process process = device.deviceProcess();
        if (process != null && process.isAlive()) {
            process.destroy();
        }
    }

    /**
     * Ensures that the Android Virtual Device (AVD) specified in the settings exists.
     * If it does not exist, it attempts to create it if configured to do so.
     *
     * @param device the device settings containing the AVD name
     * @throws IllegalStateException if the AVD does not exist and cannot be created
     */
    private void ensureAvdExists(DeviceSettings device) {
        CommandResult result = commandRunner.run(List.of(avdmanager(), "list", "avd"), Duration.ofSeconds(30));
        if (result.output().contains("Name: " + device.avdName())) {
            LOGGER.debug("Android AVD '{}' already exists", device.avdName());
            return;
        }
        if (!config.android().createAvdIfMissing()) {
            LOGGER.error("Android AVD '{}' does not exist and automatic creation is disabled", device.avdName());
            throw new IllegalStateException("AVD does not exist and android.createAvdIfMissing is false: "
                    + device.avdName());
        }

        List<String> command = new ArrayList<>();
        command.add(avdmanager());
        command.add("create");
        command.add("avd");
        command.add("--force");
        command.add("--name");
        command.add(device.avdName());
        command.add("--package");
        command.add(config.android().systemImage());
        command.add("--device");
        command.add(config.android().deviceProfile());

        CommandResult createResult = commandRunner.run(command, Duration.ofMinutes(2));
        if (!createResult.isSuccess()) {
            LOGGER.error("Could not create Android AVD '{}': {}", device.avdName(), createResult.output());
            throw new IllegalStateException("Could not create AVD " + device.avdName() + ": "
                    + createResult.output());
        }
        LOGGER.info("Android AVD '{}' created", device.avdName());
    }

    /**
     * Starts the Android emulator process for the specified device.
     *
     * @param device the device settings
     * @return the started Process object
     * @throws LocalEnvironmentException if the emulator fails to start
     */
    private Process startEmulator(DeviceSettings device) {
        List<String> command = new ArrayList<>();
        command.add(emulator());
        command.add("-avd");
        command.add(device.avdName());

        if (config.android().headless()) {
            command.add("-no-window");
            command.add("-no-audio");
        }

        if (!device.udid().isBlank() && device.udid().startsWith("emulator-") && !hasPortArg()) {
            command.add("-port");
            command.add(device.udid().substring("emulator-".length()));
        }

        command.addAll(config.android().emulatorArgs());

        Path logPath = Path.of("target", "orchestration-logs", "emulator-" + device.id() + ".log");
        try {
            Files.createDirectories(logPath.getParent());
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectErrorStream(true);
            builder.redirectOutput(ProcessBuilder.Redirect.appendTo(logPath.toFile()));
            LOGGER.debug("Starting Android emulator with command '{}' and log '{}'", String.join(" ", command),
                    logPath);
            return builder.start();
        } catch (IOException e) {
            LOGGER.error("Could not start Android emulator '{}'", device.avdName(), e);
            throw new LocalEnvironmentException(System.lineSeparator()
                    + "Could not start Android emulator." + System.lineSeparator()
                    + System.lineSeparator()
                    + "Command: " + String.join(" ", command) + System.lineSeparator()
                    + "Log file: " + logPath + System.lineSeparator()
                    + System.lineSeparator()
                    + "Check that the Android Emulator package is installed and that android.sdkRoot points to "
                    + "a valid Android SDK.", e);
        }
    }

    /**
     * Waits until the Android device is fully booted and ready.
     *
     * @param device the device settings
     * @param process the emulator process
     * @throws IllegalStateException if the device fails to become ready within the timeout
     */
    private void waitUntilReady(DeviceSettings device, Process process) {
        long deadline = System.nanoTime() + config.orchestration().startupTimeout().toNanos();
        while (System.nanoTime() < deadline) {
            if (process != null && !process.isAlive() && !isReady(device)) {
                LOGGER.error("Android emulator '{}' exited before becoming ready", device.id());
                throw new IllegalStateException("Emulator exited before becoming ready: " + device);
            }
            if (isReady(device)) {
                unlock(device);
                return;
            }
            sleep();
        }
        LOGGER.error("Timed out waiting for Android device '{}' to become ready", device.id());
        throw new IllegalStateException("Timed out waiting for Android device to become ready: " + device);
    }

    /**
     * Checks if the Android device is ready by verifying its status in adb and
     * checking the 'sys.boot_completed' property.
     *
     * @param device the device settings
     * @return true if the device is ready, false otherwise
     */
    private boolean isReady(DeviceSettings device) {
        String udid = device.udid();
        if (udid.isBlank()) {
            return false;
        }
        CommandResult devices = commandRunner.run(List.of(adb(), "devices"), Duration.ofSeconds(10));
        if (!devices.output().contains(udid + "\tdevice")) {
            return false;
        }
        CommandResult bootCompleted = commandRunner.run(
                List.of(adb(), "-s", udid, "shell", "getprop", "sys.boot_completed"),
                Duration.ofSeconds(10)
        );
        return bootCompleted.output().trim().equals("1");
    }

    /**
     * Sends a keyevent to unlock the Android device screen.
     *
     * @param device the device settings
     */
    private void unlock(DeviceSettings device) {
        if (device.udid().isBlank()) {
            return;
        }
        commandRunner.run(List.of(adb(), "-s", device.udid(), "shell", "input", "keyevent", "82"),
                Duration.ofSeconds(10));
    }

    private boolean hasPortArg() {
        List<String> args = config.android().emulatorArgs();
        return args.contains("-port") || args.stream().anyMatch(arg -> arg.startsWith("-port "));
    }

    private String adb() {
        return toolResolver.androidTool(config.android().sdkRoot(), "platform-tools", "adb");
    }

    private String emulator() {
        return toolResolver.androidTool(config.android().sdkRoot(), "emulator", "emulator");
    }

    private String avdmanager() {
        return toolResolver.avdmanager(config.android().sdkRoot());
    }

    private void sleep() {
        try {
            Thread.sleep(2_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for Android device", e);
        }
    }

    /**
     * Represents a started Android device and its management state.
     *
     * @param process the emulator process, or null if it was already running
     * @param managedByFramework true if the device lifecycle is managed by this framework
     */
    public record StartedDevice(Process process, boolean managedByFramework) {
    }
}
