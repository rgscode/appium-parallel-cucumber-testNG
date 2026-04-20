package driver;

import mobile.runtime.config.TestConfig.DeviceSettings;
import io.appium.java_client.AppiumDriver;
import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.options.UiAutomator2Options;
import io.appium.java_client.ios.IOSDriver;
import io.appium.java_client.ios.options.XCUITestOptions;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.Map;
import mobile.runtime.execution.RuntimeDevice;
import org.openqa.selenium.MutableCapabilities;

public class DriverFactory {

    public AppiumDriver create(RuntimeDevice runtimeDevice) {
        DeviceSettings device = runtimeDevice.settings();
        URL serverUrl = toUrl(runtimeDevice);
        if (device.isAndroid()) {
            return new AndroidDriver(serverUrl, androidOptions(runtimeDevice));
        }
        if (device.isIos()) {
            return new IOSDriver(serverUrl, iosOptions(runtimeDevice));
        }
        throw new IllegalArgumentException("Unsupported platform: " + device.platform());
    }

    private UiAutomator2Options androidOptions(RuntimeDevice runtimeDevice) {
        DeviceSettings device = runtimeDevice.settings();
        UiAutomator2Options options = new UiAutomator2Options();
        options.setCapability("platformName", "Android");
        options.setCapability("automationName", "UiAutomator2");
        options.setCapability("deviceName", device.name());
        if (runtimeDevice.isBrowserStack()) {
            setIfPresent(options, "udid", device.udid());
        }
        setIfPresent(options, "platformVersion", device.platformVersion());
        setIfPresent(options, "app", device.app());
        setIfPresent(options, "appPackage", device.appPackage());
        setIfPresent(options, "appActivity", device.appActivity());
        if (runtimeDevice.isBrowserStack() && device.systemPort() > 0) {
            options.setCapability("systemPort", device.systemPort());
        }
        applyExtraCapabilities(options, device);
        applyRuntimeCapabilities(options, runtimeDevice);
        return options;
    }

    private XCUITestOptions iosOptions(RuntimeDevice runtimeDevice) {
        DeviceSettings device = runtimeDevice.settings();
        XCUITestOptions options = new XCUITestOptions();
        options.setCapability("platformName", "iOS");
        options.setCapability("automationName", "XCUITest");
        options.setCapability("deviceName", device.name());
        if (runtimeDevice.isBrowserStack()) {
            setIfPresent(options, "udid", device.udid());
        }
        setIfPresent(options, "platformVersion", device.platformVersion());
        setIfPresent(options, "app", device.app());
        setIfPresent(options, "bundleId", device.bundleId());
        if (runtimeDevice.isBrowserStack() && device.wdaLocalPort() > 0) {
            options.setCapability("wdaLocalPort", device.wdaLocalPort());
        }
        applyExtraCapabilities(options, device);
        applyRuntimeCapabilities(options, runtimeDevice);
        return options;
    }

    private void setIfPresent(MutableCapabilities options, String name, String value) {
        if (value != null && !value.isBlank()) {
            options.setCapability(name, value);
        }
    }

    private void applyExtraCapabilities(MutableCapabilities options, DeviceSettings device) {
        for (Map.Entry<String, Object> entry : device.capabilities().entrySet()) {
            options.setCapability(entry.getKey(), entry.getValue());
        }
    }

    private void applyRuntimeCapabilities(MutableCapabilities options, RuntimeDevice runtimeDevice) {
        for (Map.Entry<String, Object> entry : runtimeDevice.capabilities().entrySet()) {
            options.setCapability(entry.getKey(), entry.getValue());
        }
    }

    private URL toUrl(RuntimeDevice runtimeDevice) {
        try {
            return runtimeDevice.appiumServerUrl().toURL();
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException("Invalid Appium server URL: " + runtimeDevice.appiumServerUrl(), e);
        }
    }
}
