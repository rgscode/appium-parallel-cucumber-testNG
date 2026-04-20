package mobile.runtime.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Use case responsible for stopping the mobile runtime.
 * It shuts down the orchestrator and releases any resources.
 */
public class StopMobileRuntimeUseCase {
    private static final Logger LOGGER = LoggerFactory.getLogger(StopMobileRuntimeUseCase.class);

    /**
     * Stops the given mobile runtime.
     *
     * @param runtime the mobile runtime to stop
     */
    public void stop(MobileRuntime runtime) {
        if (runtime != null) {
            LOGGER.info("Stopping mobile runtime for config '{}'", runtime.config().source());
            runtime.orchestrator().stop();
            LOGGER.info("Mobile runtime stopped");
        }
    }
}
