package mobile.runtime.apk;

import mobile.runtime.config.TestConfig.DeviceSettings;
import mobile.runtime.exception.LocalEnvironmentException;
import mobile.runtime.port.CommandExecutor;
import mobile.runtime.shell.CommandResult;
import mobile.runtime.shell.ToolResolver;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles the installation of APK files on Android devices.
 * It scans a directory for APKs, selects the appropriate ones based on
 * configuration policies or version overrides, and installs them using adb.
 */
public class AndroidApkInstaller {
    private static final Logger LOGGER = LoggerFactory.getLogger(AndroidApkInstaller.class);

    private final ApkInstallSettings settings;
    private final CommandExecutor commandRunner;
    private final ToolResolver toolResolver;
    private final ApkMetadataReader metadataReader = new ApkMetadataReader();
    private List<ApkArtifact> selectedApks;

    /**
     * Constructs an AndroidApkInstaller.
     *
     * @param settings the APK installation settings
     * @param commandRunner the executor for running shell commands
     * @param toolResolver the resolver for locating Android SDK tools
     */
    public AndroidApkInstaller(
            ApkInstallSettings settings,
            CommandExecutor commandRunner,
            ToolResolver toolResolver
    ) {
        this.settings = settings;
        this.commandRunner = commandRunner;
        this.toolResolver = toolResolver;
    }

    /**
     * Installs selected APKs on the specified Android device.
     *
     * @param device the device settings
     * @param sdkRoot the path to the Android SDK root
     * @throws LocalEnvironmentException if installation fails or device UDID is missing
     */
    public void install(DeviceSettings device, String sdkRoot) {
        if (!settings.enabled() || !device.isAndroid()) {
            LOGGER.debug("Skipping APK installation for device '{}'", device.id());
            return;
        }
        if (device.udid().isBlank()) {
            LOGGER.error("Could not install APKs because device '{}' has no UDID", device.id());
            throw new LocalEnvironmentException(System.lineSeparator()
                    + "Could not install Android APKs." + System.lineSeparator()
                    + System.lineSeparator()
                    + "Device has no udid configured: " + device.id() + System.lineSeparator());
        }

        List<ApkArtifact> apks = selectedApks();
        if (apks.isEmpty()) {
            LOGGER.info("No Android APKs selected for installation from '{}'", settings.directory());
            return;
        }

        LOGGER.info("Installing {} Android APK(s) on device '{}'", apks.size(), device.id());
        for (ApkArtifact apk : apks) {
            install(device, sdkRoot, apk);
        }
    }

    /**
     * Lazily selects the APKs to be installed based on the configured directory and policies.
     *
     * @return a list of selected ApkArtifacts
     */
    private synchronized List<ApkArtifact> selectedApks() {
        if (selectedApks == null) {
            selectedApks = select(scanApks());
        }
        return selectedApks;
    }

    /**
     * Scans the configured directory for APK files and reads their metadata.
     *
     * @return a list of all found ApkArtifacts
     */
    private List<ApkArtifact> scanApks() {
        Path directory = settings.directory();
        if (!Files.isDirectory(directory)) {
            LOGGER.warn("Android APK directory does not exist: {}", directory);
            return List.of();
        }

        try (Stream<Path> files = Files.walk(directory)) {
            List<ApkArtifact> apks = files
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".apk"))
                    .map(metadataReader::read)
                    .toList();
            LOGGER.info("Found {} Android APK artifact(s) under '{}'", apks.size(), directory);
            return apks;
        } catch (IOException e) {
            LOGGER.error("Could not scan Android APK directory '{}'", directory, e);
            throw new LocalEnvironmentException(System.lineSeparator()
                    + "Could not scan Android APK directory." + System.lineSeparator()
                    + System.lineSeparator()
                    + "Directory: " + directory + System.lineSeparator(), e);
        }
    }

    /**
     * Selects APKs from the scanned list based on grouping, sorting, and policies.
     *
     * @param apks the list of all found APKs
     * @return the list of APKs selected for installation
     */
    private List<ApkArtifact> select(List<ApkArtifact> apks) {
        if (apks.isEmpty()) {
            return List.of();
        }

        Map<String, List<ApkArtifact>> byGroup = new LinkedHashMap<>();
        for (ApkArtifact apk : apks) {
            byGroup.computeIfAbsent(apk.groupKey(), key -> new ArrayList<>()).add(apk);
        }

        List<ApkArtifact> selected = new ArrayList<>();
        Set<String> matchedOverrides = new LinkedHashSet<>();
        for (List<ApkArtifact> group : byGroup.values()) {
            group.sort(ApkArtifact.newestFirst());
            List<ApkArtifact> groupSelection = settings.versionOverride().isEmpty()
                    ? selectByPolicy(group)
                    : selectByOverride(group, matchedOverrides);
            List<ApkArtifact> orderedSelection = new ArrayList<>(groupSelection);
            orderedSelection.sort(ApkArtifact.oldestFirst());
            selected.addAll(orderedSelection);
        }

        validateOverrides(matchedOverrides);
        LOGGER.info("Selected {} Android APK artifact(s) for installation", selected.size());
        return List.copyOf(selected);
    }

    /**
     * Selects APKs from a group based on the 'includePreviousVersions' and 'previousVersions' settings.
     *
     * @param group a list of APKs in the same group, sorted newest first
     * @return the selected APKs from the group
     */
    private List<ApkArtifact> selectByPolicy(List<ApkArtifact> group) {
        int limit = settings.includePreviousVersions() ? settings.previousVersions() + 1 : 1;
        return group.stream()
                .limit(limit)
                .toList();
    }

    /**
     * Selects APKs from a group based on the version overrides configured.
     *
     * @param group a list of APKs in the same group
     * @param matchedOverrides a set to keep track of which overrides were satisfied
     * @return the selected APKs from the group
     */
    private List<ApkArtifact> selectByOverride(List<ApkArtifact> group, Set<String> matchedOverrides) {
        List<ApkArtifact> selected = new ArrayList<>();
        for (ApkArtifact apk : group) {
            for (String requestedVersion : settings.versionOverride()) {
                if (apk.matchesVersion(requestedVersion)) {
                    selected.add(apk);
                    matchedOverrides.add(requestedVersion);
                    break;
                }
            }
        }
        return selected;
    }

    /**
     * Validates that all requested version overrides were found.
     *
     * @param matchedOverrides the set of satisfied overrides
     * @throws LocalEnvironmentException if any override was not satisfied
     */
    private void validateOverrides(Set<String> matchedOverrides) {
        if (settings.versionOverride().isEmpty()) {
            return;
        }

        List<String> missing = settings.versionOverride().stream()
                .filter(version -> !matchedOverrides.contains(version))
                .toList();
        if (!missing.isEmpty()) {
            LOGGER.error("Configured APK version override did not match any APK: {}", missing);
            throw new LocalEnvironmentException(System.lineSeparator()
                    + "Configured Android APK version override did not match any APK." + System.lineSeparator()
                    + System.lineSeparator()
                    + "Requested versions: " + String.join(", ", missing) + System.lineSeparator()
                    + "APK directory: " + settings.directory() + System.lineSeparator());
        }
    }

    /**
     * Installs a single APK on the specified device using 'adb install'.
     *
     * @param device the device settings
     * @param sdkRoot the Android SDK root
     * @param apk the APK artifact to install
     */
    private void install(DeviceSettings device, String sdkRoot, ApkArtifact apk) {
        List<String> command = new ArrayList<>();
        command.add(toolResolver.androidTool(sdkRoot, "platform-tools", "adb"));
        command.add("-s");
        command.add(device.udid());
        command.add("install");
        command.add("-r");
        if (settings.allowDowngrade()) {
            command.add("-d");
        }
        command.add(apk.path().toString());

        CommandResult result = commandRunner.run(command, settings.timeout());
        if (result.isSuccess()) {
            LOGGER.info("Installed APK '{}' on device '{}'", apk.path().getFileName(), device.id());
            return;
        }

        LOGGER.error("Could not install APK '{}' on device '{}': {}", apk.path(), device.id(), result.output());
        throw new LocalEnvironmentException(System.lineSeparator()
                + "Could not install Android APK." + System.lineSeparator()
                + System.lineSeparator()
                + "Device: " + device.id() + " (" + device.udid() + ")" + System.lineSeparator()
                + "APK: " + apk.path() + System.lineSeparator()
                + "Package: " + valueOrFallback(apk.packageName(), apk.groupKey()) + System.lineSeparator()
                + "Version: " + apk.displayVersion() + System.lineSeparator()
                + "Command: " + String.join(" ", command) + System.lineSeparator()
                + System.lineSeparator()
                + "Output:" + System.lineSeparator()
                + result.output() + System.lineSeparator());
    }

    private String valueOrFallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
