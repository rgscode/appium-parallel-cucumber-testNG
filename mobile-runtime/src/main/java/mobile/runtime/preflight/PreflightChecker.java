package mobile.runtime.preflight;

import mobile.runtime.config.TestConfig;
import mobile.runtime.config.TestConfig.DeviceSettings;
import mobile.runtime.exception.LocalEnvironmentException;
import mobile.runtime.shell.ToolResolver;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Performs preflight checks to ensure that the local environment is correctly
 * configured for mobile test execution. It checks for the presence of
 * required tools like Appium, adb, Android Emulator, and Xcode tools.
 */
public class PreflightChecker {
    private static final Logger LOGGER = LoggerFactory.getLogger(PreflightChecker.class);

    private final TestConfig config;
    private final ToolResolver toolResolver;

    /**
     * Constructs a PreflightChecker.
     *
     * @param config the test configuration
     * @param toolResolver the resolver for locating tools
     */
    public PreflightChecker(TestConfig config, ToolResolver toolResolver) {
        this.config = config;
        this.toolResolver = toolResolver;
    }

    /**
     * Validates the local environment based on the devices configured in the test config.
     *
     * @throws LocalEnvironmentException if any required tool is missing or misconfigured
     */
    public void validate() {
        List<String> problems = new ArrayList<>();
        List<String> fixes = new ArrayList<>();

        if (config.orchestration().manageAppium()) {
            requirePathTool(
                    config.appium().binary(),
                    "Appium server",
                    "Install Appium or set appium.binary in the YAML. Example: npm install -g appium",
                    problems,
                    fixes
            );
        }

        boolean hasAndroid = config.devices().stream().anyMatch(DeviceSettings::isAndroid);
        boolean hasAndroidEmulator = config.devices().stream()
                .anyMatch(device -> device.isAndroid() && device.isEmulator());
        boolean hasIos = config.devices().stream().anyMatch(DeviceSettings::isIos);

        if (hasAndroid) {
            validateAndroidSdkRoot(problems, fixes);
            requireOptional(
                    toolResolver.findAndroidTool(config.android().sdkRoot(), "platform-tools", "adb"),
                    "Android platform tool 'adb'",
                    androidToolFix("adb", "platform-tools"),
                    problems,
                    fixes
            );
        }

        if (hasAndroidEmulator && config.orchestration().manageDevices()) {
            requireOptional(
                    toolResolver.findAndroidTool(config.android().sdkRoot(), "emulator", "emulator"),
                    "Android Emulator binary",
                    androidToolFix("emulator", "emulator"),
                    problems,
                    fixes
            );
            requireOptional(
                    toolResolver.findAvdmanager(config.android().sdkRoot()),
                    "Android command-line tool 'avdmanager'",
                    androidToolFix("avdmanager", "cmdline-tools/latest/bin"),
                    problems,
                    fixes
            );
        }

        if (hasIos) {
            validateIos(problems, fixes);
        }

        if (!problems.isEmpty()) {
            LOGGER.warn("Local mobile runtime preflight failed with {} problem(s)", problems.size());
            throw new LocalEnvironmentException(format(problems, fixes));
        }
        LOGGER.info("Local mobile runtime preflight passed");
    }

    /**
     * Validates that the Android SDK root directory exists if configured.
     *
     * @param problems the list of identified problems
     * @param fixes the list of suggested fixes
     */
    private void validateAndroidSdkRoot(List<String> problems, List<String> fixes) {
        String sdkRoot = config.android().sdkRoot();
        if (sdkRoot == null || sdkRoot.isBlank()) {
            return;
        }
        Path sdkPath = Path.of(sdkRoot);
        if (!Files.isDirectory(sdkPath)) {
            problems.add("Configured Android SDK path does not exist: " + sdkRoot);
            fixes.add("Fix android.sdkRoot in the YAML or set ANDROID_HOME/ANDROID_SDK_ROOT to a valid SDK path.");
        }
    }

    /**
     * Validates that the current environment is macOS and xcrun is available for iOS tests.
     *
     * @param problems the list of identified problems
     * @param fixes the list of suggested fixes
     */
    private void validateIos(List<String> problems, List<String> fixes) {
        String os = System.getProperty("os.name").toLowerCase();
        if (!os.contains("mac")) {
            problems.add("iOS local orchestration requires macOS, but this machine is " + System.getProperty("os.name"));
            fixes.add("Run iOS local tests on a macOS runner with Xcode, or use a remote provider for iOS.");
            return;
        }
        requirePathTool(
                "xcrun",
                "Xcode command-line tool 'xcrun'",
                "Install Xcode and select it with: sudo xcode-select -s /Applications/Xcode.app/Contents/Developer",
                problems,
                fixes
        );
    }

    private void requirePathTool(
            String command,
            String label,
            String fix,
            List<String> problems,
            List<String> fixes
    ) {
        requireOptional(toolResolver.findInPath(command), label, fix, problems, fixes);
    }

    private void requireOptional(
            Optional<Path> path,
            String label,
            String fix,
            List<String> problems,
            List<String> fixes
    ) {
        if (path.isPresent()) {
            return;
        }
        problems.add("Missing " + label + ".");
        fixes.add(fix);
    }

    private String androidToolFix(String command, String location) {
        return "Install Android SDK tools and expose '" + command + "' via PATH, or set android.sdkRoot in the YAML. "
                + "Expected location under SDK: " + location;
    }

    private String format(List<String> problems, List<String> fixes) {
        StringBuilder message = new StringBuilder();
        message.append(System.lineSeparator())
                .append("Local mobile test environment is not ready.")
                .append(System.lineSeparator())
                .append(System.lineSeparator())
                .append("Missing prerequisites:")
                .append(System.lineSeparator());

        for (String problem : problems) {
            message.append(" - ").append(problem).append(System.lineSeparator());
        }

        message.append(System.lineSeparator())
                .append("How to fix:")
                .append(System.lineSeparator());

        fixes.stream().distinct().forEach(fix ->
                message.append(" - ").append(fix).append(System.lineSeparator())
        );

        message.append(System.lineSeparator())
                .append("Current config: ")
                .append(config.source())
                .append(System.lineSeparator());

        return message.toString();
    }
}
