package mobile.runtime.execution;

import mobile.runtime.application.MobileRuntime;
import mobile.runtime.application.StartMobileRuntimeUseCase;
import mobile.runtime.application.StopMobileRuntimeUseCase;
import mobile.runtime.config.TestConfig;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Global test environment manager.
 * Provides static access to the mobile runtime and handles its lifecycle.
 */
public class TestEnvironment {
    private static final Logger LOGGER = LoggerFactory.getLogger(TestEnvironment.class);
    private static final StartMobileRuntimeUseCase START_RUNTIME = new StartMobileRuntimeUseCase(
            new ExecutionOrchestratorFactory()
    );
    private static final StopMobileRuntimeUseCase STOP_RUNTIME = new StopMobileRuntimeUseCase();

    private static MobileRuntime runtime;
    private static RuntimeException startupFailure;

    private TestEnvironment() {
    }

    /**
     * Starts the mobile runtime if it hasn't been started yet.
     * Synchronized to ensure thread-safe initialization.
     *
     * @throws RuntimeException if the startup fails
     */
    public static synchronized void start() {
        if (runtime != null) {
            LOGGER.debug("Mobile runtime already started");
            return;
        }
        if (startupFailure != null) {
            LOGGER.error("Mobile runtime startup previously failed; rethrowing cached failure");
            throw startupFailure;
        }
        try {
            runtime = START_RUNTIME.start(TestConfig.load());
        } catch (RuntimeException e) {
            startupFailure = e;
            LOGGER.error("Mobile runtime startup failed", e);
            throw e;
        }
    }

    /**
     * Stops the mobile runtime and releases resources.
     */
    public static synchronized void stop() {
        LOGGER.debug("Test environment stop requested");
        STOP_RUNTIME.stop(runtime);
        runtime = null;
        startupFailure = null;
    }

    /**
     * Gets the current test configuration, starting the runtime if necessary.
     *
     * @return the test configuration
     */
    public static TestConfig config() {
        start();
        return runtime.config();
    }

    /**
     * Gets the list of active devices, starting the runtime if necessary.
     *
     * @return a list of active devices, or an empty list if startup failed
     */
    public static List<RuntimeDevice> devices() {
        if (startupFailure != null) {
            return List.of();
        }
        start();
        return runtime.devices();
    }
}
