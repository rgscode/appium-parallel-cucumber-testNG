package mobile.runtime.browserstack;

import mobile.runtime.config.TestConfig;
import mobile.runtime.config.TestConfig.BrowserStackSettings;
import mobile.runtime.config.TestConfig.DeviceSettings;
import mobile.runtime.exception.LocalEnvironmentException;
import mobile.runtime.execution.ExecutionOrchestrator;
import mobile.runtime.execution.RuntimeDevice;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Orchestrates test execution on BrowserStack App Automate.
 * It handles app resolution (uploading if necessary) and prepares the
 * {@link RuntimeDevice} instances with appropriate BrowserStack capabilities.
 */
public class BrowserStackExecutionOrchestrator implements ExecutionOrchestrator {
    private static final Logger LOGGER = LoggerFactory.getLogger(BrowserStackExecutionOrchestrator.class);

    private final TestConfig config;
    private final BrowserStackAppUploader appUploader;

    /**
     * Constructs a BrowserStackExecutionOrchestrator.
     *
     * @param config the test configuration
     */
    public BrowserStackExecutionOrchestrator(TestConfig config) {
        this.config = config;
        this.appUploader = new BrowserStackAppUploader();
    }

    /**
     * Starts the orchestration by resolving the app and preparing the runtime devices.
     *
     * @return a list of prepared RuntimeDevice instances
     */
    @Override
    public List<RuntimeDevice> start() {
        BrowserStackSettings browserStack = config.browserStack();
        validate(browserStack);
        String app = appUploader.resolveApp(browserStack);

        LOGGER.info("Preparing BrowserStack runtime with {} device(s)", config.devices().size());
        List<RuntimeDevice> devices = new ArrayList<>();
        for (DeviceSettings device : config.devices()) {
            LOGGER.info("Preparing BrowserStack device '{}'", device.name());
            devices.add(RuntimeDevice.builder()
                    .settings(device)
                    .appiumServerUrl(URI.create(browserStack.hubUrl()))
                    .target("browserstack")
                    .capabilities(capabilities(browserStack, device, app))
                    .build());
        }
        return List.copyOf(devices);
    }

    @Override
    public void stop() {
        // No teardown needed for BrowserStack orchestration
    }

    /**
     * Validates that the necessary BrowserStack settings (credentials, hub URL) are provided.
     *
     * @param browserStack the BrowserStack settings
     * @throws LocalEnvironmentException if required settings are missing
     */
    private void validate(BrowserStackSettings browserStack) {
        if (browserStack.userName().isBlank() || browserStack.accessKey().isBlank()) {
            LOGGER.error("BrowserStack credentials are not configured");
            throw new LocalEnvironmentException(System.lineSeparator()
                    + "BrowserStack credentials are not configured." + System.lineSeparator()
                    + System.lineSeparator()
                    + "Set BROWSERSTACK_USERNAME and BROWSERSTACK_ACCESS_KEY, or set browserstack.userName "
                    + "and browserstack.accessKey in the YAML config." + System.lineSeparator());
        }
        if (browserStack.hubUrl().isBlank()) {
            LOGGER.error("BrowserStack hub URL is not configured");
            throw new LocalEnvironmentException(System.lineSeparator()
                    + "BrowserStack hub URL is not configured." + System.lineSeparator());
        }
    }

    /**
     * Constructs the Appium capabilities for a BrowserStack session.
     *
     * @param browserStack the BrowserStack settings
     * @param device the device settings
     * @param app the BrowserStack app URL
     * @return a map of Appium capabilities
     */
    private Map<String, Object> capabilities(
            BrowserStackSettings browserStack,
            DeviceSettings device,
            String app
    ) {
        Map<String, Object> capabilities = new LinkedHashMap<>();
        capabilities.put("app", app);
        capabilities.put("bstack:options", browserStackOptions(browserStack, device));
        return capabilities;
    }

    /**
     * Constructs the 'bstack:options' part of the BrowserStack capabilities.
     *
     * @param browserStack the BrowserStack settings
     * @param device the device settings
     * @return a map of BrowserStack specific options
     */
    private Map<String, Object> browserStackOptions(BrowserStackSettings browserStack, DeviceSettings device) {
        Map<String, Object> options = new LinkedHashMap<>(browserStack.capabilities());
        LOGGER.debug("Building BrowserStack options for device '{}'", device.name());
        options.put("userName", browserStack.userName());
        options.put("accessKey", browserStack.accessKey());
        options.put("projectName", browserStack.projectName());
        options.put("buildName", browserStack.buildName());
        options.put("sessionName", device.name());
        options.put("debug", browserStack.debug());
        options.put("deviceLogs", browserStack.deviceLogs());
        options.put("appiumLogs", browserStack.appiumLogs());
        options.put("networkLogs", browserStack.networkLogs());
        options.put("idleTimeout", browserStack.idleTimeout());
        if (browserStack.local()) {
            options.put("local", true);
        }
        if (!browserStack.localIdentifier().isBlank()) {
            options.put("localIdentifier", browserStack.localIdentifier());
        }
        return options;
    }
}
