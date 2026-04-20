package mobile.runtime.apk;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

public class ApkInstallSettingsTest {
    private static final String CONFIG_PROPERTY = "apk.install.config";
    private static final String PREVIOUS_VERSIONS_PROPERTY = "apk.install.previousVersions";

    @AfterMethod
    public void clearSystemProperties() {
        System.clearProperty(CONFIG_PROPERTY);
        System.clearProperty(PREVIOUS_VERSIONS_PROPERTY);
    }

    @Test
    public void loadsSettingsFromPropertiesFile() throws IOException {
        Path apkDirectory = Files.createTempDirectory("apk-install-settings-");
        Path propertiesFile = writeProperties("""
                apk.install.enabled=false
                apk.install.directory=%s
                apk.install.includePreviousVersions=true
                apk.install.previousVersions=2
                apk.install.versionOverride=8.1, 8.0
                apk.install.allowDowngrade=true
                apk.install.timeoutSeconds=30
                """.formatted(apkDirectory));
        System.setProperty(CONFIG_PROPERTY, propertiesFile.toString());

        ApkInstallSettings settings = ApkInstallSettings.load();

        Assert.assertFalse(settings.enabled());
        Assert.assertEquals(settings.directory(), apkDirectory);
        Assert.assertTrue(settings.includePreviousVersions());
        Assert.assertEquals(settings.previousVersions(), 2);
        Assert.assertEquals(settings.versionOverride(), java.util.List.of("8.1", "8.0"));
        Assert.assertTrue(settings.allowDowngrade());
        Assert.assertEquals(settings.timeout().toSeconds(), 30);
    }

    @Test
    public void systemPropertiesOverrideFileValues() throws IOException {
        Path propertiesFile = writeProperties("""
                apk.install.previousVersions=2
                """);
        System.setProperty(CONFIG_PROPERTY, propertiesFile.toString());
        System.setProperty(PREVIOUS_VERSIONS_PROPERTY, "5");

        ApkInstallSettings settings = ApkInstallSettings.load();

        Assert.assertEquals(settings.previousVersions(), 5);
    }

    @Test
    public void clampsNegativePreviousVersionCountToZero() throws IOException {
        Path propertiesFile = writeProperties("""
                apk.install.previousVersions=-3
                """);
        System.setProperty(CONFIG_PROPERTY, propertiesFile.toString());

        ApkInstallSettings settings = ApkInstallSettings.load();

        Assert.assertEquals(settings.previousVersions(), 0);
    }

    private Path writeProperties(String content) throws IOException {
        Path propertiesFile = Files.createTempFile("apk-install-settings-", ".properties");
        Files.writeString(propertiesFile, content);
        propertiesFile.toFile().deleteOnExit();
        return propertiesFile;
    }
}
