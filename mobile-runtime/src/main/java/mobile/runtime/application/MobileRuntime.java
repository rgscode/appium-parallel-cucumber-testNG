package mobile.runtime.application;

import mobile.runtime.config.TestConfig;
import mobile.runtime.execution.ExecutionOrchestrator;
import mobile.runtime.execution.RuntimeDevice;
import java.util.Collections;
import java.util.List;

/**
 * Represents the active mobile runtime environment, containing the configuration,
 * the orchestrator managing the execution, and the list of active devices.
 */
public final class MobileRuntime {
    private final TestConfig config;
    private final ExecutionOrchestrator orchestrator;
    private final List<RuntimeDevice> devices;

    MobileRuntime(TestConfig config, ExecutionOrchestrator orchestrator, List<RuntimeDevice> devices) {
        this.config = config;
        this.orchestrator = orchestrator;
        this.devices = Collections.unmodifiableList(devices);
    }

    /**
     * Gets the test configuration used for this runtime.
     *
     * @return the test configuration
     */
    public TestConfig config() {
        return config;
    }

    /**
     * Gets the execution orchestrator managing this runtime.
     *
     * @return the execution orchestrator
     */
    public ExecutionOrchestrator orchestrator() {
        return orchestrator;
    }

    /**
     * Gets the list of active devices in this runtime.
     *
     * @return an unmodifiable list of active devices
     */
    public List<RuntimeDevice> devices() {
        return devices;
    }
}
