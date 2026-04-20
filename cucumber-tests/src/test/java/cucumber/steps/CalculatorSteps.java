package cucumber.steps;


import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.testng.Assert;
import utilities.ThreadLocalDriver;

public class CalculatorSteps extends BaseSteps {

    @Before
    public void setupCalculatorSteps() {
        setupScreens(ThreadLocalDriver.getTLDriver());
    }

    @Given("I select Android {string}")
    public void iSelectAndroid(String platform) {
    }

    @Given("I tap the {int} button")
    public void iTapTheButton(Integer value) {
        calculatorScreen.clickNumber(value);
    }

    @When("I tap the add button")
    public void iTapTheAddButton() {
        calculatorScreen.clickAdd();
    }

    @When("I tap the multiply button")
    public void iTapTheMultiplyButton() {
        calculatorScreen.clickMultiply();
    }

    @When("I enter the value {int}")
    public void iEnterTheValue(Integer value) {
        calculatorScreen.clickNumber(value);
    }

    @Then("the result should be {int}")
    public void theResultShouldBe(Integer expected) {
        calculatorScreen.clickEquals();
        Assert.assertEquals(calculatorScreen.getFinalResult(), String.valueOf(expected));
    }

}
