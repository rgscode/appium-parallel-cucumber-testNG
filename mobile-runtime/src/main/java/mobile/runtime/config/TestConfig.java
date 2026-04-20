package mobile.runtime.config;

import mobile.runtime.apk.ApkInstallSettings;
import mobile.runtime.domain.device.DeviceProfile;
import mobile.runtime.domain.execution.ExecutionTarget;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.Yaml;

/**
 * Represents the comprehensive test configuration loaded from a YAML file.
 * Includes settings for Appium, orchestration, BrowserStack, and specific platforms (Android/iOS).
 */
public class TestConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger(TestConfig.class);

    /** Default configuration file path. */
    public static final String DEFAULT_CONFIG = "src/test/resources/config/local-android.yml";

    private final String source;
    private final ExecutionTarget target;
    private final int threadCount;
    private final AppiumSettings appium;
    private final OrchestrationSettings orchestration;
    private final BrowserStackSettings browserStack;
    private final AndroidSettings android;
    private final IosSettings ios;
    private final List<DeviceSettings> devices;

    private TestConfig(
            String source,
            ExecutionTarget target,
            int threadCount,
            AppiumSettings appium,
            OrchestrationSettings orchestration,
            BrowserStackSettings browserStack,
            AndroidSettings android,
            IosSettings ios,
            List<DeviceSettings> devices
    ) {
        this.source = source;
        this.target = target;
        this.threadCount = threadCount;
        this.appium = appium;
        this.orchestration = orchestration;
        this.browserStack = browserStack;
        this.android = android;
        this.ios = ios;
        this.devices = Collections.unmodifiableList(devices);
    }

    /**
     * Loads the default test configuration.
     *
     * @return the loaded test configuration
     */
    public static TestConfig load() {
        return load(ExecutionConfigResolver.resolve(Map.of()));
    }

    /**
     * Loads the test configuration from the specified path.
     *
     * @param configPath the path to the configuration file
     * @return the loaded test configuration
     * @throws IllegalArgumentException if no devices are configured
     */
    public static TestConfig load(String configPath) {
        Map<String, Object> yaml = loadYaml(configPath);
        ExecutionTarget target = ExecutionTarget.from(string(yaml, "target", "local"));
        int threadCount = integer(yaml, "threadCount", 1);

        AppiumSettings appium = AppiumSettings.from(map(yaml, "appium"));
        OrchestrationSettings orchestration = OrchestrationSettings.from(map(yaml, "orchestration"));
        BrowserStackSettings browserStack = BrowserStackSettings.from(map(yaml, "browserstack"));
        AndroidSettings android = AndroidSettings.from(map(yaml, "android"));
        IosSettings ios = IosSettings.from(map(yaml, "ios"));

        List<DeviceSettings> devices = DeviceSettings.fromList(list(yaml, "devices"));
        if (devices.isEmpty()) {
            throw new IllegalArgumentException("No devices configured in " + configPath);
        }

        LOGGER.info("Loaded mobile runtime config '{}' with target '{}' and {} device(s)", configPath,
                target.value(), devices.size());
        return new TestConfig(configPath, target, threadCount, appium, orchestration, browserStack, android, ios, devices);
    }

    /**
     * Gets the source path of the configuration file.
     *
     * @return the configuration source
     */
    public String source() {
        return source;
    }

    /**
     * Gets the execution target value (e.g., "local", "browserstack").
     *
     * @return the execution target value
     */
    public String target() {
        return target.value();
    }

    /**
     * Gets the execution target type.
     *
     * @return the execution target type
     */
    public ExecutionTarget targetType() {
        return target;
    }

    /**
     * Gets the number of threads for parallel execution.
     *
     * @return the thread count
     */
    public int threadCount() {
        return threadCount;
    }

    /**
     * Checks if the execution is local.
     *
     * @return true if local, false otherwise
     */
    public boolean isLocal() {
        return target.isLocal();
    }

    /**
     * Checks if the execution is on BrowserStack.
     *
     * @return true if BrowserStack, false otherwise
     */
    public boolean isBrowserStack() {
        return target.isBrowserStack();
    }

    /**
     * Gets the Appium-specific settings.
     *
     * @return the Appium settings
     */
    public AppiumSettings appium() {
        return appium;
    }

    /**
     * Gets the orchestration-specific settings.
     *
     * @return the orchestration settings
     */
    public OrchestrationSettings orchestration() {
        return orchestration;
    }

    /**
     * Gets the BrowserStack-specific settings.
     *
     * @return the BrowserStack settings
     */
    public BrowserStackSettings browserStack() {
        return browserStack;
    }

    /**
     * Gets the Android-specific settings.
     *
     * @return the Android settings
     */
    public AndroidSettings android() {
        return android;
    }

    /**
     * Gets the iOS-specific settings.
     *
     * @return the iOS settings
     */
    public IosSettings ios() {
        return ios;
    }

    /**
     * Gets the list of configured devices.
     *
     * @return the list of device settings
     */
    public List<DeviceSettings> devices() {
        return devices;
    }

    private static Map<String, Object> loadYaml(String configPath) {
        Yaml parser = new Yaml();
        Path path = Path.of(configPath);
        try (InputStream input = Files.exists(path)
                ? Files.newInputStream(path)
                : classpathResource(configPath)) {
            Object loaded = parser.load(input);
            if (loaded == null) {
                return new LinkedHashMap<>();
            }
            if (!(loaded instanceof Map<?, ?> loadedMap)) {
                throw new IllegalArgumentException("YAML root must be an object: " + configPath);
            }
            return asStringObjectMap(loadedMap);
        } catch (IOException e) {
            LOGGER.error("Could not read config '{}'", configPath, e);
            throw new IllegalStateException("Could not read config " + configPath, e);
        }
    }

    private static InputStream classpathResource(String configPath) {
        String normalized = configPath.startsWith("/") ? configPath.substring(1) : configPath;
        InputStream input = Thread.currentThread().getContextClassLoader().getResourceAsStream(normalized);
        if (input == null && normalized.startsWith("src/test/resources/")) {
            input = Thread.currentThread().getContextClassLoader()
                    .getResourceAsStream(normalized.substring("src/test/resources/".length()));
        }
        if (input == null) {
            throw new IllegalArgumentException("Config file not found: " + configPath);
        }
        return input;
    }

    private static Map<String, Object> map(Map<String, Object> source, String key) {
        Object value = source.get(key);
        if (value == null) {
            return new LinkedHashMap<>();
        }
        if (!(value instanceof Map<?, ?> valueMap)) {
            throw new IllegalArgumentException("Expected object at key: " + key);
        }
        return asStringObjectMap(valueMap);
    }

    private static List<Object> list(Map<String, Object> source, String key) {
        Object value = source.get(key);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> valueList)) {
            throw new IllegalArgumentException("Expected list at key: " + key);
        }
        return new ArrayList<>(valueList);
    }

    private static Map<String, Object> asStringObjectMap(Map<?, ?> source) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            result.put(String.valueOf(entry.getKey()), entry.getValue());
        }
        return result;
    }

    private static String string(Map<String, Object> source, String key, String defaultValue) {
        Object value = source.get(key);
        if (value == null) {
            return interpolate(defaultValue);
        }
        return interpolate(String.valueOf(value));
    }

    private static boolean bool(Map<String, Object> source, String key, boolean defaultValue) {
        Object value = source.get(key);
        if (value == null) {
            return defaultValue;
        }
        return Boolean.parseBoolean(String.valueOf(value));
    }

    private static int integer(Map<String, Object> source, String key, int defaultValue) {
        Object value = source.get(key);
        if (value == null) {
            return defaultValue;
        }
        String text = String.valueOf(value);
        if ("auto".equalsIgnoreCase(text)) {
            return 0;
        }
        return Integer.parseInt(text);
    }

    private static Duration durationSeconds(Map<String, Object> source, String key, long defaultSeconds) {
        return Duration.ofSeconds(integer(source, key, (int) defaultSeconds));
    }

    private static List<String> stringList(Map<String, Object> source, String key) {
        Object value = source.get(key);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> values)) {
            throw new IllegalArgumentException("Expected string list at key: " + key);
        }
        List<String> result = new ArrayList<>();
        for (Object item : values) {
            result.add(interpolate(String.valueOf(item)));
        }
        return result;
    }

    private static Map<String, Object> objectMap(Map<String, Object> source, String key) {
        Map<String, Object> values = map(source, key);
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            Object value = entry.getValue();
            result.put(entry.getKey(), value instanceof String text ? interpolate(text) : value);
        }
        return result;
    }

    private static String interpolate(String value) {
        if (value == null) {
            return "";
        }
        String result = value;
        int start = result.indexOf("${");
        while (start >= 0) {
            int end = result.indexOf('}', start);
            if (end < 0) {
                break;
            }
            String expression = result.substring(start + 2, end);
            String[] parts = expression.split(":", 2);
            String replacement = System.getProperty(parts[0]);
            if (replacement == null) {
                replacement = System.getenv(parts[0]);
            }
            if (replacement == null) {
                replacement = parts.length > 1 ? parts[1] : "";
            }
            result = result.substring(0, start) + replacement + result.substring(end + 1);
            start = result.indexOf("${", start + replacement.length());
        }
        return result;
    }

    /**
     * Settings for Appium server execution.
     */
    public static class AppiumSettings {
        private final String host;
        private final int port;
        private final String basePath;
        private final String binary;

        private AppiumSettings(String host, int port, String basePath, String binary) {
            this.host = host;
            this.port = port;
            this.basePath = basePath;
            this.binary = binary;
        }

        static AppiumSettings from(Map<String, Object> values) {
            return new AppiumSettings(
                    string(values, "host", "127.0.0.1"),
                    integer(values, "port", 0),
                    normalizeBasePath(string(values, "basePath", "/")),
                    string(values, "binary", "appium")
            );
        }

        /**
         * Gets the Appium server host.
         *
         * @return the host address
         */
        public String host() {
            return host;
        }

        /**
         * Gets the Appium server port.
         *
         * @return the port number
         */
        public int port() {
            return port;
        }

        /**
         * Gets the Appium server base path.
         *
         * @return the base path
         */
        public String basePath() {
            return basePath;
        }

        /**
         * Gets the Appium binary command or path.
         *
         * @return the Appium binary
         */
        public String binary() {
            return binary;
        }

        private static String normalizeBasePath(String basePath) {
            if (basePath == null || basePath.isBlank() || "/".equals(basePath)) {
                return "/";
            }
            String normalized = basePath.startsWith("/") ? basePath : "/" + basePath;
            return normalized.endsWith("/") ? normalized.substring(0, normalized.length() - 1) : normalized;
        }
    }

    /**
     * Settings for test execution orchestration.
     */
    public static class OrchestrationSettings {
        private final boolean manageAppium;
        private final boolean manageDevices;
        private final boolean shutdownAfterRun;
        private final Duration startupTimeout;

        private OrchestrationSettings(
                boolean manageAppium,
                boolean manageDevices,
                boolean shutdownAfterRun,
                Duration startupTimeout
        ) {
            this.manageAppium = manageAppium;
            this.manageDevices = manageDevices;
            this.shutdownAfterRun = shutdownAfterRun;
            this.startupTimeout = startupTimeout;
        }

        static OrchestrationSettings from(Map<String, Object> values) {
            return new OrchestrationSettings(
                    bool(values, "manageAppium", true),
                    bool(values, "manageDevices", true),
                    bool(values, "shutdownAfterRun", true),
                    durationSeconds(values, "startupTimeoutSeconds", 180)
            );
        }

        /**
         * Checks if the framework should manage the Appium server lifecycle.
         *
         * @return true if managed by framework, false otherwise
         */
        public boolean manageAppium() {
            return manageAppium;
        }

        /**
         * Checks if the framework should manage the device lifecycle.
         *
         * @return true if managed by framework, false otherwise
         */
        public boolean manageDevices() {
            return manageDevices;
        }

        /**
         * Checks if the runtime should be shut down after the test run.
         *
         * @return true if shutdown is enabled, false otherwise
         */
        public boolean shutdownAfterRun() {
            return shutdownAfterRun;
        }

        /**
         * Gets the timeout for infrastructure startup.
         *
         * @return the startup timeout duration
         */
        public Duration startupTimeout() {
            return startupTimeout;
        }
    }

    /**
     * Settings for BrowserStack execution.
     */
    public static class BrowserStackSettings {
        private final String userName;
        private final String accessKey;
        private final String hubUrl;
        private final String apiUrl;
        private final String projectName;
        private final String buildName;
        private final String app;
        private final String appPath;
        private final boolean uploadApp;
        private final String customId;
        private final boolean local;
        private final String localIdentifier;
        private final boolean debug;
        private final boolean deviceLogs;
        private final boolean appiumLogs;
        private final boolean networkLogs;
        private final int idleTimeout;
        private final Map<String, Object> capabilities;

        private BrowserStackSettings(
                String userName,
                String accessKey,
                String hubUrl,
                String apiUrl,
                String projectName,
                String buildName,
                String app,
                String appPath,
                boolean uploadApp,
                String customId,
                boolean local,
                String localIdentifier,
                boolean debug,
                boolean deviceLogs,
                boolean appiumLogs,
                boolean networkLogs,
                int idleTimeout,
                Map<String, Object> capabilities
        ) {
            this.userName = userName;
            this.accessKey = accessKey;
            this.hubUrl = hubUrl;
            this.apiUrl = apiUrl;
            this.projectName = projectName;
            this.buildName = buildName;
            this.app = app;
            this.appPath = appPath;
            this.uploadApp = uploadApp;
            this.customId = customId;
            this.local = local;
            this.localIdentifier = localIdentifier;
            this.debug = debug;
            this.deviceLogs = deviceLogs;
            this.appiumLogs = appiumLogs;
            this.networkLogs = networkLogs;
            this.idleTimeout = idleTimeout;
            this.capabilities = capabilities;
        }

        static BrowserStackSettings from(Map<String, Object> values) {
            return new BrowserStackSettings(
                    string(values, "userName", "${BROWSERSTACK_USERNAME:}"),
                    string(values, "accessKey", "${BROWSERSTACK_ACCESS_KEY:}"),
                    string(values, "hubUrl", "https://hub.browserstack.com/wd/hub"),
                    string(values, "apiUrl", "https://api-cloud.browserstack.com"),
                    string(values, "projectName", "appium-parallel-tests"),
                    string(values, "buildName", "${BROWSERSTACK_BUILD_NAME:local-build}"),
                    string(values, "app", "${BROWSERSTACK_APP:}"),
                    string(values, "appPath", ""),
                    bool(values, "uploadApp", false),
                    string(values, "customId", ""),
                    bool(values, "local", false),
                    string(values, "localIdentifier", "${BROWSERSTACK_LOCAL_IDENTIFIER:}"),
                    bool(values, "debug", true),
                    bool(values, "deviceLogs", true),
                    bool(values, "appiumLogs", true),
                    bool(values, "networkLogs", false),
                    integer(values, "idleTimeout", 90),
                    objectMap(values, "capabilities")
            );
        }

        /**
         * Gets the BrowserStack user name.
         *
         * @return the user name
         */
        public String userName() {
            return userName;
        }

        /**
         * Gets the BrowserStack access key.
         *
         * @return the access key
         */
        public String accessKey() {
            return accessKey;
        }

        /**
         * Gets the BrowserStack hub URL.
         *
         * @return the hub URL
         */
        public String hubUrl() {
            return hubUrl;
        }

        /**
         * Gets the BrowserStack API URL.
         *
         * @return the API URL
         */
        public String apiUrl() {
            return apiUrl;
        }

        /**
         * Gets the BrowserStack project name.
         *
         * @return the project name
         */
        public String projectName() {
            return projectName;
        }

        /**
         * Gets the BrowserStack build name.
         *
         * @return the build name
         */
        public String buildName() {
            return buildName;
        }

        /**
         * Gets the BrowserStack app ID or URL.
         *
         * @return the app reference
         */
        public String app() {
            return app;
        }

        /**
         * Gets the local path to the app file for uploading.
         *
         * @return the app path
         */
        public String appPath() {
            return appPath;
        }

        /**
         * Checks if the app should be uploaded to BrowserStack.
         *
         * @return true if upload is enabled, false otherwise
         */
        public boolean uploadApp() {
            return uploadApp;
        }

        /**
         * Gets the custom ID for the uploaded app.
         *
         * @return the custom ID
         */
        public String customId() {
            return customId;
        }

        /**
         * Checks if BrowserStack Local is enabled.
         *
         * @return true if local is enabled, false otherwise
         */
        public boolean local() {
            return local;
        }

        /**
         * Gets the BrowserStack Local identifier.
         *
         * @return the local identifier
         */
        public String localIdentifier() {
            return localIdentifier;
        }

        /**
         * Checks if debug mode is enabled on BrowserStack.
         *
         * @return true if debug is enabled, false otherwise
         */
        public boolean debug() {
            return debug;
        }

        /**
         * Checks if device logs are enabled on BrowserStack.
         *
         * @return true if enabled, false otherwise
         */
        public boolean deviceLogs() {
            return deviceLogs;
        }

        /**
         * Checks if Appium logs are enabled on BrowserStack.
         *
         * @return true if enabled, false otherwise
         */
        public boolean appiumLogs() {
            return appiumLogs;
        }

        /**
         * Checks if network logs are enabled on BrowserStack.
         *
         * @return true if enabled, false otherwise
         */
        public boolean networkLogs() {
            return networkLogs;
        }

        /**
         * Gets the session idle timeout on BrowserStack.
         *
         * @return the idle timeout in seconds
         */
        public int idleTimeout() {
            return idleTimeout;
        }

        /**
         * Gets additional custom capabilities for BrowserStack.
         *
         * @return a map of custom capabilities
         */
        public Map<String, Object> capabilities() {
            return capabilities;
        }
    }

    /**
     * Settings for local Android execution.
     */
    public static class AndroidSettings {
        private final String sdkRoot;
        private final boolean createAvdIfMissing;
        private final boolean headless;
        private final String systemImage;
        private final String deviceProfile;
        private final List<String> emulatorArgs;

        private AndroidSettings(
                String sdkRoot,
                boolean createAvdIfMissing,
                boolean headless,
                String systemImage,
                String deviceProfile,
                List<String> emulatorArgs
        ) {
            this.sdkRoot = sdkRoot;
            this.createAvdIfMissing = createAvdIfMissing;
            this.headless = headless;
            this.systemImage = systemImage;
            this.deviceProfile = deviceProfile;
            this.emulatorArgs = emulatorArgs;
        }

        static AndroidSettings from(Map<String, Object> values) {
            String sdkRoot = string(values, "sdkRoot", "");
            if (sdkRoot.isBlank()) {
                sdkRoot = System.getenv("ANDROID_HOME");
            }
            if (sdkRoot == null || sdkRoot.isBlank()) {
                sdkRoot = System.getenv("ANDROID_SDK_ROOT");
            }
            if (sdkRoot == null) {
                sdkRoot = "";
            }
            return new AndroidSettings(
                    sdkRoot,
                    bool(values, "createAvdIfMissing", true),
                    bool(values, "headless", true),
                    string(values, "systemImage", "system-images;android-35;google_apis;x86_64"),
                    string(values, "deviceProfile", "pixel_7"),
                    stringList(values, "emulatorArgs")
            );
        }

        /**
         * Gets the Android SDK root directory.
         *
         * @return the SDK root path
         */
        public String sdkRoot() {
            return sdkRoot;
        }

        /**
         * Checks if missing AVDs (Android Virtual Devices) should be created automatically.
         *
         * @return true if creation is enabled, false otherwise
         */
        public boolean createAvdIfMissing() {
            return createAvdIfMissing;
        }

        /**
         * Checks if the emulator should run in headless mode.
         *
         * @return true if headless, false otherwise
         */
        public boolean headless() {
            return headless;
        }

        /**
         * Gets the system image to use for AVD creation.
         *
         * @return the system image ID
         */
        public String systemImage() {
            return systemImage;
        }

        /**
         * Gets the device profile to use for AVD creation.
         *
         * @return the device profile name
         */
        public String deviceProfile() {
            return deviceProfile;
        }

        /**
         * Gets additional command-line arguments for the emulator.
         *
         * @return a list of emulator arguments
         */
        public List<String> emulatorArgs() {
            return emulatorArgs;
        }
    }

    /**
     * Settings for local iOS execution.
     */
    public static class IosSettings {
        private final boolean createSimulatorIfMissing;
        private final String runtime;
        private final String deviceType;

        private IosSettings(boolean createSimulatorIfMissing, String runtime, String deviceType) {
            this.createSimulatorIfMissing = createSimulatorIfMissing;
            this.runtime = runtime;
            this.deviceType = deviceType;
        }

        static IosSettings from(Map<String, Object> values) {
            return new IosSettings(
                    bool(values, "createSimulatorIfMissing", false),
                    string(values, "runtime", ""),
                    string(values, "deviceType", "com.apple.CoreSimulator.SimDeviceType.iPhone-15")
            );
        }

        /**
         * Checks if missing simulators should be created automatically.
         *
         * @return true if creation is enabled, false otherwise
         */
        public boolean createSimulatorIfMissing() {
            return createSimulatorIfMissing;
        }

        /**
         * Gets the iOS runtime version to use for simulator creation.
         *
         * @return the iOS runtime
         */
        public String runtime() {
            return runtime;
        }

        /**
         * Gets the device type to use for simulator creation.
         *
         * @return the device type ID
         */
        public String deviceType() {
            return deviceType;
        }
    }

    /**
     * Settings for an individual device.
     */
    public static class DeviceSettings {
        private final DeviceProfile profile;

        private DeviceSettings(Map<String, Object> values) {
            this.profile = DeviceProfile.builder()
                    .id(string(values, "id", string(values, "name", "device")))
                    .name(string(values, "name", string(values, "id", "device")))
                    .platform(string(values, "platform", "android"))
                    .mode(string(values, "mode", ""))
                    .udid(string(values, "udid", ""))
                    .platformVersion(string(values, "platformVersion", ""))
                    .avdName(string(values, "avdName", ""))
                    .app(string(values, "Android", ""))
                    .appPackage(string(values, "appPackage", ""))
                    .appActivity(string(values, "appActivity", ""))
                    .bundleId(string(values, "bundleId", ""))
                    .systemPort(integer(values, "systemPort", 0))
                    .wdaLocalPort(integer(values, "wdaLocalPort", 0))
                    .capabilities(objectMap(values, "capabilities"))
                    .build();
        }

        static List<DeviceSettings> fromList(List<Object> devices) {
            List<DeviceSettings> result = new ArrayList<>();
            for (Object device : devices) {
                if (!(device instanceof Map<?, ?> map)) {
                    throw new IllegalArgumentException("Each device entry must be an object");
                }
                result.add(new DeviceSettings(asStringObjectMap(map)));
            }
            return result;
        }

        /**
         * Gets the underlying device profile.
         *
         * @return the device profile
         */
        public DeviceProfile profile() {
            return profile;
        }

        /**
         * Gets the unique identifier for the device.
         *
         * @return the device ID
         */
        public String id() {
            return profile.id();
        }

        /**
         * Gets the name of the device.
         *
         * @return the device name
         */
        public String name() {
            return profile.name();
        }

        /**
         * Gets the platform name (e.g., "android", "ios").
         *
         * @return the platform
         */
        public String platform() {
            return profile.platform();
        }

        /**
         * Gets the device mode (e.g., "emulator", "simulator", "real").
         *
         * @return the device mode
         */
        public String mode() {
            return profile.mode();
        }

        /**
         * Gets the UDID (Unique Device Identifier).
         *
         * @return the UDID
         */
        public String udid() {
            return profile.udid();
        }

        /**
         * Gets the platform version.
         *
         * @return the platform version
         */
        public String platformVersion() {
            return profile.platformVersion();
        }

        /**
         * Gets the AVD name (for Android emulators).
         *
         * @return the AVD name
         */
        public String avdName() {
            return profile.avdName();
        }

        /**
         * Gets the path or URL to the app.
         *
         * @return the app path/URL
         */
        public String app() {
            return profile.app();
        }

        /**
         * Gets the app package (for Android).
         *
         * @return the app package
         */
        public String appPackage() {
            return profile.appPackage();
        }

        /**
         * Gets the app activity (for Android).
         *
         * @return the app activity
         */
        public String appActivity() {
            return profile.appActivity();
        }

        /**
         * Gets the bundle ID (for iOS).
         *
         * @return the bundle ID
         */
        public String bundleId() {
            return profile.bundleId();
        }

        /**
         * Gets the system port (for Appium).
         *
         * @return the system port
         */
        public int systemPort() {
            return profile.systemPort();
        }

        /**
         * Gets the WebDriverAgent local port (for iOS).
         *
         * @return the WDA local port
         */
        public int wdaLocalPort() {
            return profile.wdaLocalPort();
        }

        /**
         * Gets additional custom capabilities for the device.
         *
         * @return a map of custom capabilities
         */
        public Map<String, Object> capabilities() {
            return profile.capabilities();
        }

        /**
         * Checks if the platform is Android.
         *
         * @return true if Android, false otherwise
         */
        public boolean isAndroid() {
            return profile.isAndroid();
        }

        /**
         * Checks if the platform is iOS.
         *
         * @return true if iOS, false otherwise
         */
        public boolean isIos() {
            return profile.isIos();
        }

        /**
         * Checks if the device is an emulator.
         *
         * @return true if emulator, false otherwise
         */
        public boolean isEmulator() {
            return profile.isEmulator();
        }

        /**
         * Checks if the device is a simulator.
         *
         * @return true if simulator, false otherwise
         */
        public boolean isSimulator() {
            return profile.isSimulator();
        }

        @Override
        public String toString() {
            return profile.toString();
        }
    }
}
