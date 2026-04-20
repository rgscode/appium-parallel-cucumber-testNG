package mobile.runtime.apk;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.testng.Assert;
import org.testng.annotations.Test;

public class ApkArtifactTest {

    @Test
    public void ordersArtifactsByVersionCodeBeforeVersionName() throws IOException {
        ApkArtifact older = artifact("Calculator_v8.0.apk", "8.0", 800L);
        ApkArtifact newer = artifact("Calculator_v8.1.apk", "8.1", 810L);

        List<ApkArtifact> ordered = Stream.of(older, newer)
                .sorted(ApkArtifact.newestFirst())
                .toList();

        Assert.assertEquals(ordered, List.of(newer, older));
        Assert.assertTrue(older.compareVersion(newer) < 0);
    }

    @Test
    public void comparesVersionNamesNaturallyWhenVersionCodeIsMissing() throws IOException {
        ApkArtifact versionTwo = artifact("Calculator_v2.apk", "2", null);
        ApkArtifact versionTen = artifact("Calculator_v10.apk", "10", null);

        Assert.assertTrue(versionTwo.compareVersion(versionTen) < 0);
    }

    @Test
    public void matchesVersionByNameCodeOrFileName() throws IOException {
        ApkArtifact artifact = artifact("Calculator_v8.1.apk", "8.1", 810L);

        Assert.assertTrue(artifact.matchesVersion("8.1"));
        Assert.assertTrue(artifact.matchesVersion("810"));
        Assert.assertTrue(artifact.matchesVersion("Calculator_v8.1.apk"));
        Assert.assertFalse(artifact.matchesVersion("8.0"));
    }

    @Test
    public void derivesFallbackGroupFromFileName() throws IOException {
        Path path = createApk("Calculator_v8.1.apk");

        ApkArtifact artifact = new ApkArtifact(path, "", "", "", null);

        Assert.assertEquals(artifact.groupKey(), "Calculator");
    }

    private ApkArtifact artifact(String fileName, String versionName, Long versionCode) throws IOException {
        return new ApkArtifact(createApk(fileName), "com.example.calculator", "calculator", versionName, versionCode);
    }

    private Path createApk(String fileName) throws IOException {
        Path directory = Files.createTempDirectory("apk-artifact-test-");
        Path apk = directory.resolve(fileName);
        Files.writeString(apk, "");
        apk.toFile().deleteOnExit();
        directory.toFile().deleteOnExit();
        return apk;
    }
}
