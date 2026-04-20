package mobile.runtime.execution;

import mobile.runtime.browserstack.BrowserStackExecutionOrchestrator;
import mobile.runtime.config.TestConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Factory for creating the appropriate {@link ExecutionOrchestrator} based on the test configuration.
 */
public class ExecutionOrchestratorFactory {
    private static final Logger LOGGER = LoggerFactory.getLogger(ExecutionOrchestratorFactory.class);

    /**
     * Creates an {@link ExecutionOrchestrator} for the given configuration.
     *
     * @param config the test configuration
     * @return the appropriate execution orchestrator
     * @throws IllegalArgumentException if the test target is unsupported
     */
    public ExecutionOrchestrator create(TestConfig config) {
        if (config.isLocal()) {
            LOGGER.debug("Creating local execution orchestrator");
            return new LocalExecutionOrchestrator(config);
        }
        if (config.isBrowserStack()) {
            LOGGER.debug("Creating BrowserStack execution orchestrator");
            return new BrowserStackExecutionOrchestrator(config);
        }
        LOGGER.error("Unsupported execution target '{}'", config.target());
        throw new IllegalArgumentException("Unsupported test target: " + config.target());
    }
}
