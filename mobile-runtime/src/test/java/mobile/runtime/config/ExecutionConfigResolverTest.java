package mobile.runtime.config;

import java.util.Map;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

public class ExecutionConfigResolverTest {
    private static final String CONFIG_PROPERTY = "config";
    private static final String TEST_CONFIG_PROPERTY = "test.config";

    @AfterMethod
    public void clearSystemProperties() {
        System.clearProperty(CONFIG_PROPERTY);
        System.clearProperty(TEST_CONFIG_PROPERTY);
    }

    @Test
    public void returnsSystemConfigBeforeXmlProfileFlags() {
        System.setProperty(CONFIG_PROPERTY, "custom/local.yml");

        String config = ExecutionConfigResolver.resolve(Map.of("localAndroid.enabled", "true"));

        Assert.assertEquals(config, "custom/local.yml");
    }

    @Test
    public void returnsLegacySystemConfigWhenMainPropertyIsMissing() {
        System.setProperty(TEST_CONFIG_PROPERTY, "  custom/legacy.yml  ");

        String config = ExecutionConfigResolver.resolve(Map.of());

        Assert.assertEquals(config, "custom/legacy.yml");
    }

    @Test
    public void resolvesSingleEnabledProfileFromTestNgParameters() {
        String config = ExecutionConfigResolver.resolve(Map.of(
                "localAndroid.enabled", "false",
                "localIos.enabled", "false",
                "browserStackAndroid.enabled", "true",
                "browserStackIos.enabled", "false"
        ));

        Assert.assertEquals(config, "src/test/resources/config/browserstack-android.yml");
    }

    @Test
    public void returnsDefaultConfigWhenNoProfileIsEnabled() {
        String config = ExecutionConfigResolver.resolve(Map.of());

        Assert.assertEquals(config, TestConfig.DEFAULT_CONFIG);
    }

    @Test(expectedExceptions = IllegalArgumentException.class)
    public void rejectsMultipleEnabledProfiles() {
        ExecutionConfigResolver.resolve(Map.of(
                "localAndroid.enabled", "true",
                "browserStackAndroid.enabled", "true"
        ));
    }
}
