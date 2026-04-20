package cucumber.steps;

import io.appium.java_client.AppiumDriver;
import screens.CalculatorScreen;

public class BaseSteps {
    protected CalculatorScreen calculatorScreen;

    public void setupScreens(AppiumDriver driver) {
        calculatorScreen = new CalculatorScreen(driver);
    }
}
