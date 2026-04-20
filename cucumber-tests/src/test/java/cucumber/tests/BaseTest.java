package cucumber.tests;

import driver.DriverFactory;
import io.appium.java_client.AppiumDriver;
import mobile.runtime.device.android.AndroidSessionCleaner;
import mobile.runtime.execution.RuntimeDevice;
import mobile.runtime.execution.TestEnvironment;
import org.openqa.selenium.JavascriptExecutor;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeSuite;
import utilities.ThreadLocalDriver;

public class BaseTest {
    private final DriverFactory driverFactory = new DriverFactory();
    private final AndroidSessionCleaner androidSessionCleaner = new AndroidSessionCleaner();

    @BeforeSuite(alwaysRun = true)
    public void startTestEnvironment() {
        TestEnvironment.start();
    }

    @AfterSuite(alwaysRun = true)
    public void stopTestEnvironment() {
        TestEnvironment.stop();
    }

    protected void startDriver(RuntimeDevice device) {
        ThreadLocalDriver.setTLDriver(driverFactory.create(device));
    }

    protected void stopDriver() {
        AppiumDriver driver = ThreadLocalDriver.getTLDriver();
        if (driver != null) {
            try {
                driver.quit();
            } finally {
                ThreadLocalDriver.removeTLDriver();
            }
        }
    }

    protected void prepareDeviceSession(RuntimeDevice device) {
        androidSessionCleaner.beforeSession(device, TestEnvironment.config().android().sdkRoot());
    }

    protected void cleanupDeviceSession(RuntimeDevice device) {
        androidSessionCleaner.afterSession(device, TestEnvironment.config().android().sdkRoot());
    }

    protected void markBrowserStackSession(RuntimeDevice device, String status, String reason) {
        if (device.isBrowserStack()) {
            return;
        }
        AppiumDriver driver = ThreadLocalDriver.getTLDriver();
        if (driver == null) {
            return;
        }

        ((JavascriptExecutor) driver).executeScript("browserstack_executor: {\"action\":\"setSessionStatus\","
                + "\"arguments\":{\"status\":\"" + json(status) + "\","
                + "\"reason\":\"" + json(reason) + "\"}}");
    }

    private String json(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", " ")
                .replace("\r", " ")
                .replace("\t", " ");
    }
}
