package reporting;

import io.qameta.allure.Allure;
import java.io.ByteArrayInputStream;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;

public class AllureReporter {

    public void runUiAction(TakesScreenshot screenshotDriver, String actionName, Runnable action) {
        Allure.step(actionName, () -> {
            try {
                action.run();
            } finally {
                attachScreenshot(screenshotDriver, actionName);
            }
        });
    }

    private void attachScreenshot(TakesScreenshot screenshotDriver, String actionName) {
        try {
            byte[] screenshot = screenshotDriver.getScreenshotAs(OutputType.BYTES);
            Allure.addAttachment(actionName, "image/png", new ByteArrayInputStream(screenshot), ".png");
        } catch (RuntimeException e) {
            Allure.addAttachment(actionName + " screenshot failed", "text/plain", e.getMessage());
        }
    }
}
