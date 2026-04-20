package mobile.runtime.shell;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Utility for locating system tools and Android SDK components.
 * It searches through configured paths, environment variables, and standard locations.
 */
public class ToolResolver {

    /**
     * Resolves the path to an Android tool within a specific SDK directory.
     *
     * @param sdkRoot the Android SDK root path
     * @param directory the subdirectory within the SDK (e.g., "platform-tools")
     * @param command the tool command name
     * @return the absolute path to the tool, or the command name if not found
     */
    public String androidTool(String sdkRoot, String directory, String command) {
        Optional<Path> tool = findAndroidTool(sdkRoot, directory, command);
        return tool.map(Path::toString).orElse(command);
    }

    /**
     * Resolves the path to the avdmanager tool.
     *
     * @param sdkRoot the Android SDK root path
     * @return the absolute path to avdmanager, or "avdmanager" if not found
     */
    public String avdmanager(String sdkRoot) {
        Optional<Path> tool = findAvdmanager(sdkRoot);
        return tool.map(Path::toString).orElse("avdmanager");
    }

    /**
     * Finds an Android tool in the SDK or system PATH.
     *
     * @param sdkRoot the Android SDK root path
     * @param directory the SDK subdirectory
     * @param command the tool name
     * @return an Optional containing the tool path if found
     */
    public Optional<Path> findAndroidTool(String sdkRoot, String directory, String command) {
        for (String root : sdkRoots(sdkRoot)) {
            Path tool = Path.of(root, directory, executable(command));
            if (isExecutable(tool)) {
                return Optional.of(tool);
            }
        }
        return findInPath(command);
    }

    /**
     * Specifically finds the avdmanager tool, checking standard locations.
     *
     * @param sdkRoot the Android SDK root path
     * @return an Optional containing the path to avdmanager if found
     */
    public Optional<Path> findAvdmanager(String sdkRoot) {
        for (String root : sdkRoots(sdkRoot)) {
            List<Path> candidates = List.of(
                    Path.of(root, "cmdline-tools", "latest", "bin", executable("avdmanager")),
                    Path.of(root, "tools", "bin", executable("avdmanager"))
            );
            for (Path candidate : candidates) {
                if (isExecutable(candidate)) {
                    return Optional.of(candidate);
                }
            }
        }
        return findInPath("avdmanager");
    }

    /**
     * Searches for a command in the system PATH.
     *
     * @param command the command to find
     * @return an Optional containing the path to the executable if found
     */
    public Optional<Path> findInPath(String command) {
        Path commandPath = Path.of(command);
        if (commandPath.isAbsolute() || command.contains("/") || command.contains("\\")) {
            return isExecutable(commandPath) ? Optional.of(commandPath) : Optional.empty();
        }

        String path = System.getenv("PATH");
        if (path == null || path.isBlank()) {
            return Optional.empty();
        }

        for (String directory : path.split(java.io.File.pathSeparator)) {
            for (String executableName : executableNames(command)) {
                Path candidate = Path.of(directory, executableName);
                if (isExecutable(candidate)) {
                    return Optional.of(candidate);
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Checks if a path points to a regular executable file.
     *
     * @param path the path to check
     * @return true if the path is an executable file
     */
    public boolean isExecutable(Path path) {
        return Files.isRegularFile(path) && Files.isExecutable(path);
    }

    /**
     * Finds the valid Android SDK root from multiple possible sources.
     *
     * @param sdkRoot a configured SDK root path
     * @return an Optional containing the first valid SDK directory found
     */
    public Optional<Path> findAndroidSdkRoot(String sdkRoot) {
        return sdkRoots(sdkRoot).stream()
                .map(Path::of)
                .filter(Files::isDirectory)
                .findFirst();
    }

    /**
     * Finds the Java home directory.
     *
     * @return an Optional containing the Java home path if found
     */
    public Optional<Path> findJavaHome() {
        List<String> candidates = new ArrayList<>();
        addIfPresent(candidates, System.getenv("JAVA_HOME"));
        addIfPresent(candidates, System.getProperty("java.home"));
        for (String candidate : candidates) {
            Path javaHome = Path.of(candidate);
            if (isExecutable(javaHome.resolve("bin").resolve(executable("java")))) {
                return Optional.of(javaHome);
            }
        }
        return Optional.empty();
    }

    /**
     * Appends .exe extension to the command on Windows if not already present.
     *
     * @param command the command name
     * @return the platform-specific executable name
     */
    public String executable(String command) {
        return isWindows() && !command.toLowerCase(Locale.ROOT).endsWith(".exe") ? command + ".exe" : command;
    }

    /**
     * Resolves a list of potential Android SDK root directories.
     * Checks configured path, environment variables, and standard installation locations.
     *
     * @param configuredSdkRoot the SDK root path from configuration
     * @return a list of unique potential SDK root paths
     */
    private List<String> sdkRoots(String configuredSdkRoot) {
        Set<String> roots = new LinkedHashSet<>();
        addIfPresent(roots, configuredSdkRoot);
        addIfPresent(roots, System.getProperty("ANDROID_HOME"));
        addIfPresent(roots, System.getenv("ANDROID_HOME"));
        addIfPresent(roots, System.getProperty("ANDROID_SDK_ROOT"));
        addIfPresent(roots, System.getenv("ANDROID_SDK_ROOT"));

        String userHome = System.getProperty("user.home");
        if (userHome != null && !userHome.isBlank()) {
            roots.add(Path.of(userHome, "Android", "Sdk").toString());
            roots.add(Path.of(userHome, "Library", "Android", "sdk").toString());
            if (isWindows()) {
                roots.add(Path.of(userHome, "AppData", "Local", "Android", "Sdk").toString());
            }
        }

        roots.add("/opt/android-sdk");
        roots.add("/usr/lib/android-sdk");
        return new ArrayList<>(roots);
    }

    private void addIfPresent(Set<String> values, String value) {
        if (value != null && !value.isBlank()) {
            values.add(value);
        }
    }

    private void addIfPresent(List<String> values, String value) {
        if (value != null && !value.isBlank()) {
            values.add(value);
        }
    }

    /**
     * Generates a list of potential executable names for a command.
     * On Windows, it appends various extensions from PATHEXT.
     *
     * @param command the base command name
     * @return a list of candidate executable names
     */
    private List<String> executableNames(String command) {
        List<String> names = new ArrayList<>();
        names.add(command);
        if (isWindows()) {
            String pathext = System.getenv("PATHEXT");
            if (pathext != null) {
                for (String extension : pathext.split(";")) {
                    names.add(command + extension.toLowerCase(Locale.ROOT));
                    names.add(command + extension.toUpperCase(Locale.ROOT));
                }
            }
            names.add(executable(command));
        }
        return names;
    }

    private boolean isWindows() {
        return System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
    }
}
