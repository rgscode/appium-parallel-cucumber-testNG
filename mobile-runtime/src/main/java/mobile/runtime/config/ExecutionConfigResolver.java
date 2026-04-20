package mobile.runtime.config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Utility class to resolve the test configuration file path based on system properties,
 * TestNG parameters, or active profiles.
 */
public final class ExecutionConfigResolver {
    private static final Logger LOGGER = LoggerFactory.getLogger(ExecutionConfigResolver.class);

    private static final String CONFIG_PROPERTY = "config";
    private static final String TEST_CONFIG_PROPERTY = "test.config";

    private static final Map<String, String> PROFILE_CONFIGS = profileConfigs();

    private ExecutionConfigResolver() {
    }

    /**
     * Resolves the configuration file path.
     * The resolution order is:
     * 1. System property 'config' or 'test.config'
     * 2. TestNG parameter 'config' or 'test.config'
     * 3. Enabled profile parameter (e.g., 'localAndroid.enabled')
     * 4. Default configuration path
     *
     * @param parameters TestNG parameters
     * @return the resolved configuration file path
     * @throws IllegalArgumentException if multiple profiles are enabled
     */
    public static String resolve(Map<String, String> parameters) {
        String systemConfig = firstNonBlank(System.getProperty(CONFIG_PROPERTY), System.getProperty(TEST_CONFIG_PROPERTY));
        if (systemConfig != null) {
            LOGGER.debug("Resolved execution config from system property: {}", systemConfig);
            return systemConfig;
        }

        String explicitConfig = firstNonBlank(parameters.get(CONFIG_PROPERTY), parameters.get(TEST_CONFIG_PROPERTY));
        if (explicitConfig != null) {
            LOGGER.debug("Resolved execution config from TestNG parameter: {}", explicitConfig);
            return explicitConfig;
        }

        List<Map.Entry<String, String>> enabledProfiles = PROFILE_CONFIGS.entrySet().stream()
                .filter(entry -> enabled(parameters.get(entry.getKey())))
                .toList();

        if (enabledProfiles.size() > 1) {
            LOGGER.warn("Multiple TestNG execution profiles are enabled: {}",
                    enabledProfiles.stream().map(Map.Entry::getKey).toList());
            throw new IllegalArgumentException("Only one TestNG execution profile can be enabled at a time: "
                    + enabledProfiles.stream().map(Map.Entry::getKey).toList());
        }

        if (enabledProfiles.size() == 1) {
            LOGGER.debug("Resolved execution config from profile '{}'", enabledProfiles.get(0).getKey());
            return enabledProfiles.get(0).getValue();
        }

        LOGGER.debug("No execution config override found; using default config '{}'", TestConfig.DEFAULT_CONFIG);
        return TestConfig.DEFAULT_CONFIG;
    }

    private static boolean enabled(String value) {
        return Boolean.parseBoolean(value);
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first.trim();
        }
        if (second != null && !second.isBlank()) {
            return second.trim();
        }
        return null;
    }

    private static Map<String, String> profileConfigs() {
        Map<String, String> profiles = new LinkedHashMap<>();
        profiles.put("localAndroid.enabled", "src/test/resources/config/local-android.yml");
        profiles.put("localIos.enabled", "src/test/resources/config/local-ios.yml");
        profiles.put("browserStackAndroid.enabled", "src/test/resources/config/browserstack-android.yml");
        profiles.put("browserStackIos.enabled", "src/test/resources/config/browserstack-ios.yml");
        return Map.copyOf(profiles);
    }
}
