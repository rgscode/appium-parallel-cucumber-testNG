package mobile.runtime.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

public class TestConfigTest {
    private static final String BROWSERSTACK_USER_PROPERTY = "BROWSERSTACK_USERNAME";

    @AfterMethod
    public void clearSystemProperties() {
        System.clearProperty(BROWSERSTACK_USER_PROPERTY);
    }

    @Test
    public void loadsLocalAndroidConfigValues() throws IOException {
        Path configFile = writeConfig("""
                target: local
                threadCount: 2
                appium:
                  host: 0.0.0.0
                  port: 4723
                  basePath: wd/hub
                  binary: appium
                orchestration:
                  manageAppium: false
                  manageDevices: false
                  shutdownAfterRun: false
                  startupTimeoutSeconds: 15
                android:
                  sdkRoot: /opt/android-sdk
                  createAvdIfMissing: false
                  headless: false
                  emulatorArgs:
                    - -no-snapshot
                devices:
                  - id: Pixel Local
                    name: Pixel 7 API 35
                    platform: android
                    mode: emulator
                    udid: emulator-5554
                    platformVersion: "15"
                    avdName: Pixel_7_API_35
                    appPackage: com.google.android.calculator
                    appActivity: .Calculator
                    systemPort: 8201
                    capabilities:
                      locale: en_US
                """);

        TestConfig config = TestConfig.load(configFile.toString());

        Assert.assertTrue(config.isLocal());
        Assert.assertEquals(config.threadCount(), 2);
        Assert.assertEquals(config.appium().host(), "0.0.0.0");
        Assert.assertEquals(config.appium().port(), 4723);
        Assert.assertEquals(config.appium().basePath(), "/wd/hub");
        Assert.assertFalse(config.orchestration().manageAppium());
        Assert.assertFalse(config.orchestration().manageDevices());
        Assert.assertFalse(config.orchestration().shutdownAfterRun());
        Assert.assertEquals(config.orchestration().startupTimeout().toSeconds(), 15);
        Assert.assertEquals(config.android().sdkRoot(), "/opt/android-sdk");
        Assert.assertFalse(config.android().createAvdIfMissing());
        Assert.assertFalse(config.android().headless());
        Assert.assertEquals(config.android().emulatorArgs(), java.util.List.of("-no-snapshot"));
        Assert.assertEquals(config.devices().size(), 1);
        Assert.assertEquals(config.devices().get(0).id(), "Pixel_Local");
        Assert.assertEquals(config.devices().get(0).systemPort(), 8201);
        Assert.assertEquals(config.devices().get(0).capabilities().get("locale"), "en_US");
    }

    @Test
    public void interpolatesBrowserStackValuesFromSystemPropertiesAndFallbacks() throws IOException {
        System.setProperty(BROWSERSTACK_USER_PROPERTY, "browserstack-user");
        Path configFile = writeConfig("""
                target: browserstack
                browserstack:
                  userName: ${BROWSERSTACK_USERNAME:missing-user}
                  accessKey: ${BROWSERSTACK_ACCESS_KEY:fallback-key}
                  app: bs://already-uploaded-app
                  capabilities:
                    appiumVersion: ${BROWSERSTACK_APPIUM_VERSION:2.0.0}
                devices:
                  - name: iPhone 15
                    platform: ios
                """);

        TestConfig config = TestConfig.load(configFile.toString());

        Assert.assertTrue(config.isBrowserStack());
        Assert.assertEquals(config.browserStack().userName(), "browserstack-user");
        Assert.assertEquals(config.browserStack().accessKey(), "fallback-key");
        Assert.assertEquals(config.browserStack().app(), "bs://already-uploaded-app");
        Assert.assertEquals(config.browserStack().capabilities().get("appiumVersion"), "2.0.0");
        Assert.assertTrue(config.devices().get(0).isIos());
        Assert.assertTrue(config.devices().get(0).isSimulator());
    }

    @Test(expectedExceptions = IllegalArgumentException.class)
    public void rejectsConfigWithoutDevices() throws IOException {
        Path configFile = writeConfig("""
                target: local
                devices: []
                """);

        TestConfig.load(configFile.toString());
    }

    private Path writeConfig(String content) throws IOException {
        Path configFile = Files.createTempFile("mobile-runtime-config-", ".yml");
        Files.writeString(configFile, content);
        configFile.toFile().deleteOnExit();
        return configFile;
    }
}
