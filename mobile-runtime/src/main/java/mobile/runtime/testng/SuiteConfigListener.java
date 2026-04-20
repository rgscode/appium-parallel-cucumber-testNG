package mobile.runtime.testng;

import mobile.runtime.config.ExecutionConfigResolver;
import mobile.runtime.config.TestConfig;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testng.IAlterSuiteListener;
import org.testng.xml.XmlSuite;

/**
 * A TestNG listener that alters the test suite configuration based on the
 * loaded {@link TestConfig}. It adjusts the thread count and data provider
 * thread count to match the number of available devices and configured thread count.
 */
public class SuiteConfigListener implements IAlterSuiteListener {
    private static final Logger LOGGER = LoggerFactory.getLogger(SuiteConfigListener.class);

    /**
     * Alters the given TestNG suites by resolving the configuration and
     * setting appropriate thread counts.
     *
     * @param suites the list of XML suites to alter
     */
    @Override
    public void alter(List<XmlSuite> suites) {
        for (XmlSuite suite : suites) {
            String configPath = ExecutionConfigResolver.resolve(suite.getParameters());
            System.setProperty("config", configPath);

            TestConfig config = TestConfig.load(configPath);
            int deviceCount = Math.max(1, config.devices().size());
            int threadCount = Math.max(1, Math.min(config.threadCount(), deviceCount));
            suite.setThreadCount(threadCount);
            suite.setDataProviderThreadCount(threadCount);
            LOGGER.info("Configured TestNG suite '{}' with config '{}' and {} thread(s)", suite.getName(),
                    configPath, threadCount);
        }
    }
}
