package mobile.runtime.execution;

import java.util.List;

/**
 * Interface for orchestrating the execution of mobile tests.
 * Responsible for starting and stopping the necessary infrastructure (devices, Appium servers, etc.).
 */
public interface ExecutionOrchestrator {
    /**
     * Starts the execution infrastructure.
     *
     * @return a list of active runtime devices
     */
    List<RuntimeDevice> start();

    /**
     * Stops the execution infrastructure and releases resources.
     */
    void stop();
}
