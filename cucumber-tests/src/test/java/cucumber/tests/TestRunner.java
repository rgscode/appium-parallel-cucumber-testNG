package cucumber.tests;

import io.cucumber.testng.CucumberOptions;
import io.cucumber.testng.CucumberOptions.SnippetType;
import io.cucumber.testng.FeatureWrapper;
import io.cucumber.testng.PickleWrapper;
import io.cucumber.testng.TestNGCucumberRunner;
import java.util.List;
import mobile.runtime.execution.RuntimeDevice;
import mobile.runtime.execution.TestEnvironment;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import reporting.AllureCucumberPlugin;

@CucumberOptions(
    monochrome = true,
    tags = "@smoke",
    features = "src/test/java/cucumber/features",
    glue = "cucumber.steps",
    plugin = AllureCucumberPlugin.PLUGIN,
    snippets = SnippetType.CAMELCASE,
    publish = false
)
public class TestRunner extends BaseTest {
    private TestNGCucumberRunner testNGCucumberRunner;

    @BeforeClass(alwaysRun = true)
    public void setUpClass() {
        testNGCucumberRunner = new TestNGCucumberRunner(this.getClass());
    }

    @Test(groups = "cucumber", description = "Run Cucumber Features.", dataProvider = "scenarios")
    public void scenario(PickleWrapper pickleWrapper, FeatureWrapper featureWrapper, RuntimeDevice device)
            throws Throwable {
        device.lockSession();
        try {
            prepareDeviceSession(device);
            try {
                startDriver(device);
                testNGCucumberRunner.runScenario(pickleWrapper.getPickle());
                markBrowserStackSession(device, "passed", "Scenario passed");
            } catch (Throwable failure) {
                markBrowserStackSession(device, "failed", shortReason(failure));
                throw failure;
            } finally {
                stopDriver();
                cleanupDeviceSession(device);
            }
        } finally {
            device.unlockSession();
        }
    }

    @DataProvider(parallel = true)
    public Object[][] scenarios() {
        Object[][] scenarios = testNGCucumberRunner.provideScenarios();
        List<RuntimeDevice> devices = TestEnvironment.devices();
        Object[][] matrix = new Object[scenarios.length * devices.size()][3];

        int index = 0;
        for (RuntimeDevice device : devices) {
            for (Object[] scenario : scenarios) {
                matrix[index][0] = scenario[0];
                matrix[index][1] = scenario[1];
                matrix[index][2] = device;
                index++;
            }
        }
        return matrix;
    }

    @AfterClass(alwaysRun = true)
    public void tearDownClass() {
        testNGCucumberRunner.finish();
    }

    private String shortReason(Throwable failure) {
        String message = failure.getMessage();
        if (message == null || message.isBlank()) {
            message = failure.getClass().getSimpleName();
        }
        return message.length() > 250 ? message.substring(0, 250) : message;
    }
}
