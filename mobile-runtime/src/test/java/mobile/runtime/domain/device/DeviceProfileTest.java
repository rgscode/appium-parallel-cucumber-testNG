package mobile.runtime.domain.device;

import java.util.Map;
import org.testng.Assert;
import org.testng.annotations.Test;

public class DeviceProfileTest {

    @Test
    public void buildsAndroidEmulatorProfileWithDefaults() {
        DeviceProfile profile = DeviceProfile.builder()
                .name("Pixel 7 API 35")
                .platform(MobilePlatform.ANDROID)
                .capabilities(Map.of("locale", "en_US"))
                .build();

        Assert.assertEquals(profile.id(), "Pixel_7_API_35");
        Assert.assertEquals(profile.name(), "Pixel 7 API 35");
        Assert.assertTrue(profile.isAndroid());
        Assert.assertTrue(profile.isEmulator());
        Assert.assertEquals(profile.avdName(), "Pixel 7 API 35");
        Assert.assertEquals(profile.capabilities().get("locale"), "en_US");
    }

    @Test
    public void buildsIosSimulatorProfileWithPlatformDefaultMode() {
        DeviceProfile profile = DeviceProfile.builder()
                .id("iphone15")
                .name("iPhone 15")
                .platform("ios")
                .build();

        Assert.assertTrue(profile.isIos());
        Assert.assertTrue(profile.isSimulator());
        Assert.assertEquals(profile.platform(), "ios");
        Assert.assertEquals(profile.mode(), "simulator");
    }

    @Test(expectedExceptions = IllegalArgumentException.class)
    public void rejectsUnsupportedPlatform() {
        DeviceProfile.builder()
                .platform("windows-phone")
                .build();
    }
}
