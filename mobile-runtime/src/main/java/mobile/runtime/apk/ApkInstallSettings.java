package mobile.runtime.apk;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

/**
 * Configuration settings for APK installation on Android devices.
 * Loads settings from a properties file and system properties.
 */
public class ApkInstallSettings {
    private static final String DEFAULT_CONFIG = "src/test/resources/config/android-apk-installation.properties";

    private final boolean enabled;
    private final Path directory;
    private final boolean includePreviousVersions;
    private final int previousVersions;
    private final List<String> versionOverride;
    private final boolean allowDowngrade;
    private final Duration timeout;

    /**
     * Private constructor for ApkInstallSettings.
     */
    private ApkInstallSettings(
            boolean enabled,
            Path directory,
            boolean includePreviousVersions,
            int previousVersions,
            List<String> versionOverride,
            boolean allowDowngrade,
            Duration timeout
    ) {
        this.enabled = enabled;
        this.directory = directory;
        this.includePreviousVersions = includePreviousVersions;
        this.previousVersions = previousVersions;
        this.versionOverride = versionOverride;
        this.allowDowngrade = allowDowngrade;
        this.timeout = timeout;
    }

    /**
     * Loads the APK install settings from the default configuration path
     * or a path specified by the 'apk.install.config' system property.
     *
     * @return a new ApkInstallSettings instance
     */
    public static ApkInstallSettings load() {
        String configPath = System.getProperty("apk.install.config", DEFAULT_CONFIG);
        Properties properties = new Properties();
        loadProperties(configPath, properties);

        return new ApkInstallSettings(
                bool(properties, "apk.install.enabled", true),
                resolvePath(Path.of(text(properties, "apk.install.directory", "src/test/resources/Android/Apk"))),
                bool(properties, "apk.install.includePreviousVersions", false),
                Math.max(0, integer(properties, "apk.install.previousVersions", 3)),
                csv(properties),
                bool(properties, "apk.install.allowDowngrade", false),
                Duration.ofSeconds(Math.max(1, integer(properties, "apk.install.timeoutSeconds", 120)))
        );
    }

    /**
     * Loads properties from the given file path or classpath resource.
     *
     * @param configPath the path to the properties file
     * @param properties the properties object to fill
     */
    private static void loadProperties(String configPath, Properties properties) {
        Path path = Path.of(configPath);
        try (InputStream input = Files.exists(path)
                ? Files.newInputStream(path)
                : classpathResource(configPath)) {
            if (input != null) {
                properties.load(input);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read APK install config " + configPath, e);
        }
    }

    private static InputStream classpathResource(String configPath) {
        configPath(configPath);
        return null;
    }

    /**
     * Normalizes the configuration path for classpath resource loading.
     *
     * @param configPath the configuration path to normalize
     */
    public static void configPath(String configPath) {
        String normalized = configPath.startsWith("/") ? configPath.substring(1) : configPath;
        InputStream input = Thread.currentThread().getContextClassLoader().getResourceAsStream(normalized);
        if (input == null && normalized.startsWith("src/test/resources/")) {
            input = Thread.currentThread().getContextClassLoader()
                    .getResourceAsStream(normalized.substring("src/test/resources/".length()));
        }
    }

    private static String text(Properties properties, String key, String defaultValue) {
        return System.getProperty(key, properties.getProperty(key, defaultValue)).trim();
    }

    private static boolean bool(Properties properties, String key, boolean defaultValue) {
        return Boolean.parseBoolean(text(properties, key, String.valueOf(defaultValue)));
    }

    private static int integer(Properties properties, String key, int defaultValue) {
        return Integer.parseInt(text(properties, key, String.valueOf(defaultValue)));
    }

    private static List<String> csv(Properties properties) {
        String value = text(properties, "apk.install.versionOverride", "");
        if (value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isBlank())
                .toList();
    }

    /**
     * Resolves a relative path to an absolute path, considering project structure.
     *
     * @param path the path to resolve
     * @return the resolved path
     */
    private static Path resolvePath(Path path) {
        if (path.isAbsolute() || Files.exists(path)) {
            return path;
        }

        Path cucumberTestsPath = Path.of("cucumber-tests").resolve(path);
        if (Files.exists(cucumberTestsPath)) {
            return cucumberTestsPath;
        }
        return path;
    }

    /**
     * @return true if APK installation is enabled
     */
    public boolean enabled() {
        return enabled;
    }

    /**
     * @return the directory where APKs are located
     */
    public Path directory() {
        return directory;
    }

    /**
     * @return true if previous versions should be included in the search
     */
    public boolean includePreviousVersions() {
        return includePreviousVersions;
    }

    /**
     * @return the number of previous versions to keep/consider
     */
    public int previousVersions() {
        return previousVersions;
    }

    /**
     * @return a list of version overrides for specific applications
     */
    public List<String> versionOverride() {
        return versionOverride;
    }

    /**
     * @return true if app downgrades are allowed during installation
     */
    public boolean allowDowngrade() {
        return allowDowngrade;
    }

    /**
     * @return the maximum duration to wait for APK installation
     */
    public Duration timeout() {
        return timeout;
    }
}
