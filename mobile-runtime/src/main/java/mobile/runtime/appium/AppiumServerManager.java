package mobile.runtime.appium;

import mobile.runtime.config.TestConfig;
import mobile.runtime.config.TestConfig.DeviceSettings;
import mobile.runtime.exception.LocalEnvironmentException;
import mobile.runtime.execution.RuntimeDevice;
import mobile.runtime.shell.ToolResolver;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Manages the lifecycle of Appium servers, including starting new instances
 * on allocated ports and stopping them when no longer needed.
 */
public class AppiumServerManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(AppiumServerManager.class);

    private final TestConfig config;
    private final PortAllocator portAllocator;
    private final ToolResolver toolResolver;
    private final HttpClient client;

    /**
     * Constructs an AppiumServerManager.
     *
     * @param config the test configuration
     * @param portAllocator the allocator for local ports
     * @param toolResolver the resolver for locating binaries
     */
    public AppiumServerManager(TestConfig config, PortAllocator portAllocator, ToolResolver toolResolver) {
        this.config = config;
        this.portAllocator = portAllocator;
        this.toolResolver = toolResolver;
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    /**
     * Starts an Appium server for the specified device.
     * If a server is already running on the target port, it is reused.
     *
     * @param device the device settings
     * @return a StartedAppiumServer object
     * @throws IllegalStateException if the server cannot be started or reached
     */
    public StartedAppiumServer start(DeviceSettings device) {
        int port = portAllocator.allocate(config.appium().port());
        URI serverUrl = serverUrl(config.appium().host(), port, config.appium().basePath());
        if (isReady(serverUrl)) {
            LOGGER.info("Reusing existing Appium server at {}", serverUrl);
            return new StartedAppiumServer(serverUrl, null, false);
        }

        if (!config.orchestration().manageAppium()) {
            LOGGER.error("Appium is not ready at {} and framework management is disabled", serverUrl);
            throw new IllegalStateException("Appium is not ready at " + serverUrl
                    + " and orchestration.manageAppium is false");
        }

        LOGGER.info("Starting Appium server for device '{}' at {}", device.id(), serverUrl);
        Process process = startProcess(device, port);
        waitUntilReady(serverUrl, process);
        LOGGER.info("Appium server is ready for device '{}' at {}", device.id(), serverUrl);
        return new StartedAppiumServer(serverUrl, process, true);
    }

    /**
     * Stops the Appium server associated with the given runtime device
     * if it was managed by the framework.
     *
     * @param device the runtime device
     */
    public void stop(RuntimeDevice device) {
        Process process = device.appiumProcess();
        if (process == null || !device.appiumManagedByFramework() || !config.orchestration().shutdownAfterRun()) {
            LOGGER.debug("Skipping Appium stop for device '{}'", device.settings().id());
            return;
        }
        LOGGER.info("Stopping managed Appium server for device '{}'", device.settings().id());
        process.destroy();
        try {
            if (!process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
        }
    }

    /**
     * Starts the Appium process using the configured binary and arguments.
     *
     * @param device the device settings
     * @param port the port to run Appium on
     * @return the started Process object
     * @throws LocalEnvironmentException if the process fails to start
     */
    private Process startProcess(DeviceSettings device, int port) {
        List<String> command = new ArrayList<>();
        command.add(toolResolver.findInPath(config.appium().binary())
                .map(Path::toString)
                .orElse(config.appium().binary()));
        command.add("--address");
        command.add(config.appium().host());
        command.add("--port");
        command.add(String.valueOf(port));
        command.add("--base-path");
        command.add(config.appium().basePath());

        Path logPath = Path.of("target", "orchestration-logs", "appium-" + device.id() + ".log");
        try {
            Files.createDirectories(logPath.getParent());
            ProcessBuilder builder = new ProcessBuilder(command);
            configureEnvironment(builder);
            builder.redirectErrorStream(true);
            builder.redirectOutput(ProcessBuilder.Redirect.appendTo(logPath.toFile()));
            LOGGER.debug("Starting Appium with command '{}' and log '{}'", String.join(" ", command), logPath);
            return builder.start();
        } catch (IOException e) {
            LOGGER.error("Could not start Appium server for device '{}'", device.id(), e);
            throw new LocalEnvironmentException(System.lineSeparator()
                    + "Could not start Appium server." + System.lineSeparator()
                    + System.lineSeparator()
                    + "Command: " + String.join(" ", command) + System.lineSeparator()
                    + "Log file: " + logPath + System.lineSeparator()
                    + System.lineSeparator()
                    + "Install Appium or set appium.binary in the YAML config.", e);
        }
    }

    /**
     * Configures the environment variables for the Appium process,
     * including ANDROID_HOME and JAVA_HOME.
     *
     * @param builder the ProcessBuilder to configure
     */
    private void configureEnvironment(ProcessBuilder builder) {
        toolResolver.findAndroidSdkRoot(config.android().sdkRoot())
                .map(Path::toString)
                .ifPresent(sdkRoot -> {
                    builder.environment().putIfAbsent("ANDROID_HOME", sdkRoot);
                    builder.environment().putIfAbsent("ANDROID_SDK_ROOT", sdkRoot);
                });
        toolResolver.findJavaHome()
                .map(Path::toString)
                .ifPresent(javaHome -> builder.environment().putIfAbsent("JAVA_HOME", javaHome));
    }

    /**
     * Waits until the Appium server at the specified URL returns a success status.
     *
     * @param serverUrl the Appium server URL
     * @param process the Appium process
     * @throws IllegalStateException if the server fails to become ready within the timeout
     */
    private void waitUntilReady(URI serverUrl, Process process) {
        long deadline = System.nanoTime() + config.orchestration().startupTimeout().toNanos();
        while (System.nanoTime() < deadline) {
            if (!process.isAlive()) {
                throw new IllegalStateException("Appium exited before becoming ready: " + serverUrl);
            }
            if (isReady(serverUrl)) {
                return;
            }
            sleep();
        }
        throw new IllegalStateException("Timed out waiting for Appium to become ready: " + serverUrl);
    }

    /**
     * Checks if the Appium server at the given URL is ready by calling its /status endpoint.
     *
     * @param serverUrl the Appium server URL
     * @return true if ready, false otherwise
     */
    private boolean isReady(URI serverUrl) {
        try {
            HttpRequest request = HttpRequest.newBuilder(statusUrl(serverUrl))
                    .timeout(Duration.ofSeconds(2))
                    .GET()
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() >= 200 && response.statusCode() < 300;
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return false;
        }
    }

    private URI statusUrl(URI serverUrl) {
        String base = serverUrl.toString();
        if (base.endsWith("/")) {
            return URI.create(base + "status");
        }
        return URI.create(base + "/status");
    }

    private URI serverUrl(String host, int port, String basePath) {
        String path = "/".equals(basePath) ? "" : basePath;
        return URI.create("http://" + host + ":" + port + path);
    }

    private void sleep() {
        try {
            Thread.sleep(1_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for Appium", e);
        }
    }

    /**
     * Represents an Appium server that has been started or ensured to be ready.
     */
    public static class StartedAppiumServer {
        private final URI url;
        private final Process process;
        private final boolean managedByFramework;

        /**
         * Constructs a StartedAppiumServer.
         *
         * @param url the URL of the Appium server
         * @param process the Appium process, or null if it was already running
         * @param managedByFramework true if the server lifecycle is managed by this framework
         */
        public StartedAppiumServer(URI url, Process process, boolean managedByFramework) {
            this.url = url;
            this.process = process;
            this.managedByFramework = managedByFramework;
        }

        /**
         * @return the URL of the Appium server
         */
        public URI url() {
            return url;
        }

        /**
         * @return the Appium process, or null if not managed by the framework
         */
        public Process process() {
            return process;
        }

        /**
         * @return true if the server lifecycle is managed by the framework
         */
        public boolean managedByFramework() {
            return managedByFramework;
        }
    }
}
