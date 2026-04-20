package mobile.runtime.device.android;

import mobile.runtime.config.TestConfig.DeviceSettings;
import mobile.runtime.execution.RuntimeDevice;
import mobile.runtime.shell.CommandRunner;
import mobile.runtime.shell.ToolResolver;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cleans up Android device state before and after test sessions.
 * This includes removing port forwards and stopping Appium-related services like UiAutomator2.
 */
public class AndroidSessionCleaner {
    private static final Logger LOGGER = LoggerFactory.getLogger(AndroidSessionCleaner.class);
    private static final List<String> UIAUTOMATOR2_PACKAGES = List.of(
            "io.appium.uiautomator2.server",
            "io.appium.uiautomator2.server.test"
    );

    private final CommandRunner commandRunner = new CommandRunner();
    private final ToolResolver toolResolver = new ToolResolver();

    /**
     * Performs cleanup before a new session starts on the given device.
     *
     * @param runtimeDevice the device to clean
     * @param sdkRoot the path to the Android SDK root
     */
    public void beforeSession(RuntimeDevice runtimeDevice, String sdkRoot) {
        DeviceSettings device = runtimeDevice.settings();
        if (!device.isAndroid() || device.udid().isBlank()) {
            return;
        }

        LOGGER.debug("Cleaning Android session state before session for device '{}'", device.id());
        removeSystemPortForward(device, sdkRoot);
        stopUiAutomator2(device, sdkRoot);
    }

    /**
     * Performs cleanup after a session has ended on the given device.
     *
     * @param runtimeDevice the device to clean
     * @param sdkRoot the path to the Android SDK root
     */
    public void afterSession(RuntimeDevice runtimeDevice, String sdkRoot) {
        DeviceSettings device = runtimeDevice.settings();
        if (!device.isAndroid() || device.udid().isBlank()) {
            return;
        }

        LOGGER.debug("Cleaning Android session state after session for device '{}'", device.id());
        removeSystemPortForward(device, sdkRoot);
    }

    /**
     * Removes any existing adb port forward for the system port configured for the device.
     *
     * @param device the device settings
     * @param sdkRoot the Android SDK root
     */
    private void removeSystemPortForward(DeviceSettings device, String sdkRoot) {
        if (device.systemPort() <= 0) {
            return;
        }
        runQuietly(List.of(
                adb(sdkRoot),
                "-s",
                device.udid(),
                "forward",
                "--remove",
                "tcp:" + device.systemPort()
        ));
    }

    /**
     * Force-stops the UiAutomator2 server packages on the device to ensure a clean state.
     *
     * @param device the device settings
     * @param sdkRoot the Android SDK root
     */
    private void stopUiAutomator2(DeviceSettings device, String sdkRoot) {
        for (String packageName : UIAUTOMATOR2_PACKAGES) {
            runQuietly(List.of(
                    adb(sdkRoot),
                    "-s",
                    device.udid(),
                    "shell",
                    "am",
                    "force-stop",
                    packageName
            ));
        }
    }

    /**
     * Runs a command and ignores any exceptions, logging a warning instead.
     *
     * @param command the command to run
     */
    private void runQuietly(List<String> command) {
        try {
            commandRunner.run(command, Duration.ofSeconds(10));
        } catch (RuntimeException ignored) {
            LOGGER.warn("Ignoring Android session cleanup command failure: {}", String.join(" ", command));
        }
    }

    private String adb(String sdkRoot) {
        return toolResolver.androidTool(sdkRoot, "platform-tools", "adb");
    }
}
