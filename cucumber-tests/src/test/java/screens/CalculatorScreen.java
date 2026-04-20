package screens;

import io.appium.java_client.AppiumDriver;
import io.appium.java_client.pagefactory.AndroidFindBy;
import java.util.LinkedList;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

public class CalculatorScreen extends BaseScreen {

    public CalculatorScreen(AppiumDriver driver) {
        super(driver);
    }

    @AndroidFindBy(accessibility = "minus")
    WebElement sub;

    @AndroidFindBy(accessibility = "multiply")
    WebElement mult;

    @AndroidFindBy(accessibility = "divide")
    WebElement div;

    @AndroidFindBy(accessibility = "percent")
    WebElement perc;

    @AndroidFindBy(accessibility = "clear")
    WebElement clear;

    @AndroidFindBy(accessibility = "delete")
    WebElement delete;

    @AndroidFindBy(id = "op_sqrt")
    WebElement sqrt;

    @AndroidFindBy(id = "result_preview")
    WebElement partialResult;

    public void clickAdd() {
        WebElement add = this.driver.findElement(By.id("com.google.android.calculator:id/op_add"));
        tap(add, "Tap add operator");
    }

    public void clickSubtract() {
        tap(sub, "Tap subtract operator");
    }

    public void clickMultiply() {
        tap(mult, "Tap multiply operator");
    }

    public void clickDivide() {
        tap(div, "Tap divide operator");
    }

    public void clickPercent() {
        tap(perc, "Tap percent operator");
    }

    public void clickEquals() {
        WebElement equals = this.driver.findElement(By.id("com.google.android.calculator:id/eq"));
        tap(equals, "Tap equals");
    }

    public void clickClear() {
        tap(clear, "Tap clear");
    }

    public void clickDelete() {
        tap(delete, "Tap delete");
    }

    public void clickSquareRoot() {
        tap(sqrt, "Tap square root");
    }

    public String getFinalResult() {
        WebElement result = this.driver.findElement(By.id("com.google.android.calculator:id/result_final"));
        return result.getText();
    }

    public void clickNumber(int num) {
        LinkedList<Integer> stack = new LinkedList<>();

        if (num == 0) {
            WebElement digit = this.driver.findElement(By.id("com.google.android.calculator:id/digit_" + num));
            tap(digit, "Tap digit " + num);
        }

        while (num > 0) {
            stack.push(num % 10);
            num = num / 10;
        }

        while (!stack.isEmpty()) {
            Integer digitValue = stack.pop();
            WebElement digit = this.driver.findElement(By.id("com.google.android.calculator:id/digit_" + digitValue));
            tap(digit, "Tap digit " + digitValue);
        }
    }
}
