package screens;

import io.appium.java_client.AppiumDriver;
import io.appium.java_client.pagefactory.AppiumFieldDecorator;
import java.time.Duration;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.openqa.selenium.support.PageFactory;
import reporting.AllureReporter;

public class BaseScreen {
    protected AppiumDriver driver;
    protected WebDriverWait wait;
    private final AllureReporter allureReporter = new AllureReporter();

    public BaseScreen(AppiumDriver driver) {
        this.driver = driver;
        wait = new WebDriverWait(driver, Duration.ofSeconds(15));
        PageFactory.initElements(new AppiumFieldDecorator(driver), this);
    }

    protected void waitAndClick(By by) {
        runUiAction("Click visible element: " + by, () ->
                wait.until(ExpectedConditions.visibilityOfElementLocated(by)).click()
        );
    }

    protected void click(By by) {
        runUiAction("Click element: " + by, () -> driver.findElement(by).click());
    }

    protected void type(WebElement element) {
        tap(element, "Tap element");
    }

    protected void hideKeyboard() {
        runUiAction("Hide keyboard", () -> driver.navigate().back());
    }

    protected List<WebElement> waitAndFindElements(By by) {
        return wait.until(ExpectedConditions.visibilityOfAllElementsLocatedBy(by));
    }

    protected WebElement waitAndFindElement(By by) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(by));
    }

    protected String getText(By by) {
        return waitAndFindElement(by).getText();
    }


    protected void waitForElementToBeClickable(WebElement element){
        new WebDriverWait(driver, Duration.ofSeconds(5))
                .until(ExpectedConditions.elementToBeClickable(element));

    }

    protected void waitForElementToBeVisible(WebElement element){
        new WebDriverWait(driver, Duration.ofSeconds(5))
                .until(ExpectedConditions.visibilityOf(element));

    }

    protected void sendKey(By by, String text) {
        runUiAction("Type '" + text + "' into element: " + by, () -> waitAndFindElement(by).sendKeys(text));
    }

    protected void tap(WebElement element, String actionName) {
        runUiAction(actionName, () -> {
            waitForElementToBeClickable(element);
            element.click();
        });
    }

    protected void runUiAction(String actionName, Runnable action) {
        allureReporter.runUiAction((TakesScreenshot) driver, actionName, action);
    }
}
