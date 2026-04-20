package mobile.runtime.application;

import mobile.runtime.config.TestConfig;
import mobile.runtime.execution.ExecutionOrchestrator;
import mobile.runtime.execution.ExecutionOrchestratorFactory;
import mobile.runtime.execution.RuntimeDevice;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Use case responsible for starting the mobile runtime.
 * It creates the appropriate execution orchestrator and initializes the devices.
 */
public class StartMobileRuntimeUseCase {
    private static final Logger LOGGER = LoggerFactory.getLogger(StartMobileRuntimeUseCase.class);

    private final ExecutionOrchestratorFactory orchestratorFactory;

    /**
     * Constructs a new StartMobileRuntimeUseCase.
     *
     * @param orchestratorFactory the factory to create execution orchestrators
     */
    public StartMobileRuntimeUseCase(ExecutionOrchestratorFactory orchestratorFactory) {
        this.orchestratorFactory = orchestratorFactory;
    }

    /**
     * Starts the mobile runtime based on the provided configuration.
     *
     * @param config the test configuration
     * @return the started mobile runtime
     */
    public MobileRuntime start(TestConfig config) {
        LOGGER.info("Starting mobile runtime using target '{}' and config '{}'", config.target(), config.source());
        ExecutionOrchestrator orchestrator = orchestratorFactory.create(config);
        List<RuntimeDevice> devices = orchestrator.start();
        LOGGER.info("Mobile runtime started with {} device(s)", devices.size());
        return new MobileRuntime(config, orchestrator, devices);
    }
}
