package mobile.runtime.browserstack;

import mobile.runtime.config.TestConfig.BrowserStackSettings;
import mobile.runtime.exception.LocalEnvironmentException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles the uploading of mobile applications (APK, AAB, IPA) to BrowserStack.
 * It ensures the app is either already a BrowserStack reference or uploads it
 * from the local filesystem.
 */
public class BrowserStackAppUploader {
    private static final Logger LOGGER = LoggerFactory.getLogger(BrowserStackAppUploader.class);

    private static final Pattern APP_URL = Pattern.compile("\"app_url\"\\s*:\\s*\"([^\"]+)\"");

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();

    /**
     * Resolves the application to be used on BrowserStack.
     * If 'uploadApp' is true and the app is a local file, it uploads it.
     * Otherwise, it returns the configured app reference.
     *
     * @param settings the BrowserStack settings
     * @return the BrowserStack app URL (bs://...)
     * @throws LocalEnvironmentException if the app file is missing or unsupported
     */
    public String resolveApp(BrowserStackSettings settings) {
        if (!settings.app().isBlank() && (!settings.uploadApp() || isAppReference(settings.app()))) {
            LOGGER.info("Using configured BrowserStack app reference");
            return settings.app();
        }

        Path appPath = resolvePath(Path.of(settings.appPath().isBlank() ? settings.app() : settings.appPath()));
        if (!Files.isRegularFile(appPath)) {
            LOGGER.error("BrowserStack app path does not exist or is not a regular file: {}", appPath);
            throw new LocalEnvironmentException(System.lineSeparator()
                    + "BrowserStack app is not configured." + System.lineSeparator()
                    + System.lineSeparator()
                    + "Set browserstack.app to a BrowserStack app id like bs://..., "
                    + "or set browserstack.uploadApp=true with browserstack.appPath pointing to an APK/AAB/IPA file."
                    + System.lineSeparator()
                    + "Resolved app path: " + appPath + System.lineSeparator());
        }
        validateSupportedAppFile(appPath);
        LOGGER.info("Uploading app '{}' to BrowserStack", appPath.getFileName());
        return upload(settings, appPath);
    }

    /**
     * Uploads the application file to BrowserStack using their REST API.
     *
     * @param settings the BrowserStack settings
     * @param appPath the path to the application file
     * @return the app_url returned by BrowserStack
     */
    private String upload(BrowserStackSettings settings, Path appPath) {
        String boundary = "----codex-browserstack-" + UUID.randomUUID();
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(uploadUri(settings))
                    .timeout(Duration.ofMinutes(5))
                    .header("Authorization", basicAuth(settings))
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(multipartBody(boundary, appPath, settings.customId()));

            HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                LOGGER.error("BrowserStack app upload failed with status {}", response.statusCode());
                throw new LocalEnvironmentException(System.lineSeparator()
                        + "Could not upload app to BrowserStack." + System.lineSeparator()
                        + System.lineSeparator()
                        + "Status: " + response.statusCode() + System.lineSeparator()
                        + "Response: " + response.body() + System.lineSeparator());
            }

            Matcher matcher = APP_URL.matcher(response.body());
            if (!matcher.find()) {
                LOGGER.error("BrowserStack upload response did not include app_url");
                throw new LocalEnvironmentException(System.lineSeparator()
                        + "BrowserStack upload response did not include app_url." + System.lineSeparator()
                        + System.lineSeparator()
                        + "Response: " + response.body() + System.lineSeparator());
            }
            LOGGER.info("BrowserStack app upload finished");
            return matcher.group(1);
        } catch (IOException e) {
            LOGGER.error("Could not upload app to BrowserStack", e);
            throw new LocalEnvironmentException(System.lineSeparator()
                    + "Could not upload app to BrowserStack." + System.lineSeparator()
                    + System.lineSeparator()
                    + "Check network connectivity and BrowserStack credentials." + System.lineSeparator(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOGGER.error("Interrupted while uploading app to BrowserStack", e);
            throw new LocalEnvironmentException(System.lineSeparator()
                    + "Interrupted while uploading app to BrowserStack." + System.lineSeparator(), e);
        }
    }

    /**
     * Constructs the multipart body for the upload request.
     *
     * @param boundary the multipart boundary
     * @param appPath the path to the app file
     * @param customId an optional custom ID for the BrowserStack upload
     * @return a BodyPublisher for the multipart body
     * @throws IOException if the file cannot be read
     */
    private HttpRequest.BodyPublisher multipartBody(String boundary, Path appPath, String customId) throws IOException {
        List<byte[]> chunks = new ArrayList<>();
        chunks.add(("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + appPath.getFileName() + "\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        chunks.add(Files.readAllBytes(appPath));
        chunks.add("\r\n".getBytes(StandardCharsets.UTF_8));

        if (customId != null && !customId.isBlank()) {
            chunks.add(("--" + boundary + "\r\n"
                    + "Content-Disposition: form-data; name=\"custom_id\"\r\n\r\n"
                    + customId + "\r\n").getBytes(StandardCharsets.UTF_8));
        }

        chunks.add(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return HttpRequest.BodyPublishers.ofByteArrays(chunks);
    }

    private URI uploadUri(BrowserStackSettings settings) {
        String apiUrl = settings.apiUrl().endsWith("/")
                ? settings.apiUrl().substring(0, settings.apiUrl().length() - 1)
                : settings.apiUrl();
        return URI.create(apiUrl + "/app-automate/upload");
    }

    private String basicAuth(BrowserStackSettings settings) {
        String token = settings.userName() + ":" + settings.accessKey();
        return "Basic " + Base64.getEncoder().encodeToString(token.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Validates that the application file extension is supported by BrowserStack.
     *
     * @param appPath the path to the app file
     */
    private void validateSupportedAppFile(Path appPath) {
        String fileName = appPath.getFileName().toString().toLowerCase(Locale.ROOT);
        if (fileName.endsWith(".apk") || fileName.endsWith(".aab")
                || fileName.endsWith(".xapk") || fileName.endsWith(".ipa")) {
            return;
        }
        LOGGER.error("Unsupported BrowserStack app file '{}'", appPath);
        throw new LocalEnvironmentException(System.lineSeparator()
                + "Unsupported BrowserStack app file." + System.lineSeparator()
                + System.lineSeparator()
                + "Expected .apk, .aab, .xapk, or .ipa. File: " + appPath + System.lineSeparator());
    }

    private boolean isAppReference(String value) {
        String app = value.trim().toLowerCase(Locale.ROOT);
        if (app.startsWith("bs://")) {
            return true;
        }
        return !(app.endsWith(".apk") || app.endsWith(".aab")
                || app.endsWith(".xapk") || app.endsWith(".ipa"));
    }

    private Path resolvePath(Path path) {
        if (path.isAbsolute() || Files.exists(path)) {
            return path;
        }

        Path cucumberTestsPath = Path.of("cucumber-tests").resolve(path);
        if (Files.exists(cucumberTestsPath)) {
            return cucumberTestsPath;
        }
        return path;
    }
}
