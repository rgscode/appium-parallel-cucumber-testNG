# appium-parallel-tests
Appium parallel tests and Wireless Mobile Device Lab

## Modules

The project is organized as a Maven reactor with three modules:

- `mobile-runtime`: local/remote device orchestration, Appium server startup,
  Android emulator/iOS simulator management, APK installation and YAML parsing.
  See `mobile-runtime/README.md` for architecture, domain model and logging details.
- `allure`: Allure adapter wiring and reusable reporting helpers.
- `cucumber-tests`: Cucumber features, steps, runner, screens, TestNG suite,
  APK assets and all runtime config files.

## Local orchestration

The test runner now reads devices from YAML and starts the local stack before
running the Cucumber scenarios. Tests only start after every configured device
is ready and each device has an Appium server available.

Default Android execution:

```bash
mvn test
```

Explicit Android config:

```bash
mvn test -Dconfig=src/test/resources/config/local-android.yml
```

The TestNG XML is the default local launcher. It centralizes the execution
profile with one enabled flag at a time:

```xml
<parameter name="localAndroid.enabled" value="true"/>
<parameter name="localIos.enabled" value="false"/>
<parameter name="browserStackAndroid.enabled" value="false"/>
<parameter name="browserStackIos.enabled" value="false"/>
```

`-Dconfig=...` still has precedence over the XML flags, which keeps CI jobs
simple when the execution mode comes from pipeline variables.

iOS simulator config on macOS:

```bash
mvn test -Dconfig=src/test/resources/config/local-ios.yml
```

The iOS local stack is orchestrated, but the current `CalculatorScreen` still
uses Google Calculator locators. Add iOS locators/screens when the iOS app under
test is available.

The local orchestrator expects the required binaries to exist on the machine:

- Android: JDK, Maven, Node/Appium, Android SDK, `adb`, `emulator`, `avdmanager`.
- iOS: macOS, Xcode, Node/Appium, Appium XCUITest driver.

Install the Appium drivers once per machine:

```bash
appium driver install uiautomator2
appium driver install xcuitest
```

The framework manages what is safe to manage during the test run:

- creates an Android AVD when configured and missing;
- boots Android emulators or iOS simulators;
- waits until configured devices are ready;
- installs selected Android APKs from `cucumber-tests/src/test/resources/Android/Apk`;
- starts one Appium server per device when `appium.port: auto`;
- creates the driver sessions only after orchestration finishes;
- stops managed Appium/device processes after the suite.

Parallelism is limited to the number of configured devices. Scenarios assigned
to the same device run sequentially because UiAutomator2 can only keep one
active automation session per device/system port.

## BrowserStack

BrowserStack execution uses `target: browserstack`. In this mode the framework
does not start local devices or local Appium servers. It prepares BrowserStack
capabilities, uploads the app when configured, and points Appium sessions to the
BrowserStack hub.

Set credentials in the environment:

```bash
export BROWSERSTACK_USERNAME="your_username"
export BROWSERSTACK_ACCESS_KEY="your_access_key"
```

Run Android on BrowserStack:

```bash
mvn test -Dconfig=src/test/resources/config/browserstack-android.yml
```

The Android BrowserStack config uploads the sample APK from:

```text
cucumber-tests/src/test/resources/Android/Apk
```

To reuse an already uploaded BrowserStack app instead of uploading again:

```bash
export BROWSERSTACK_APP="bs://your_uploaded_app_id"
mvn test -Dconfig=src/test/resources/config/browserstack-android.yml -DBROWSERSTACK_UPLOAD_APP=false
```

Run iOS on BrowserStack with an existing uploaded app:

```bash
export BROWSERSTACK_APP="bs://your_uploaded_ios_app_id"
mvn test -Dconfig=src/test/resources/config/browserstack-ios.yml
```

The framework marks BrowserStack sessions as passed or failed using
`browserstack_executor` before quitting the driver.

## Android APK installation

For local Android runs, APKs under
`cucumber-tests/src/test/resources/Android/Apk` are scanned recursively and
installed on every configured Android device after the device is ready. If the
folder is empty, nothing is installed.

When multiple APK versions of the same app are found, the default behavior is to
install only the latest version. The framework reads APK manifest metadata when
possible and falls back to the folder or file name, for example:

```text
cucumber-tests/src/test/resources/Android/Apk/8.1/Calculator_v8.1 (403424005)_apkpure.com.apk
```

The installation policy is controlled by:

```text
cucumber-tests/src/test/resources/config/android-apk-installation.properties
```

Default policy:

```properties
apk.install.enabled=true
apk.install.directory=src/test/resources/Android/Apk
apk.install.includePreviousVersions=false
apk.install.previousVersions=3
apk.install.versionOverride=
apk.install.allowDowngrade=false
apk.install.timeoutSeconds=120
```

To install the latest version plus three previous versions:

```bash
mvn test -Dapk.install.includePreviousVersions=true -Dapk.install.previousVersions=3
```

To install specific versions only:

```bash
mvn test -Dapk.install.versionOverride=8.1,8.0
```

If more than one selected APK has the same package name, Android can keep only
one version installed. The framework installs older selected versions first and
newer versions last, so the latest selected version remains installed at the end.

## Allure reports

The Cucumber runner publishes Allure results to:

```text
target/allure-results
```

Every UI action routed through `BaseScreen` creates an Allure step and attaches
a PNG screenshot after the action. If the action fails, the framework still tries
to attach the current screen state before the error is reported.

Run the tests normally:

```bash
mvn test
```

Generate the static report:

```bash
mvn allure:report
```

Open the report locally:

```bash
mvn allure:serve
```

## Quality checks

The Maven reactor is configured with the Apache Maven Checkstyle Plugin using
the predefined `google_checks.xml` ruleset. The Maven plugin ships two standard
rulesets, `sun_checks.xml` and `google_checks.xml`; the Google ruleset is the
most common modern baseline for Java projects.

Run Checkstyle:

```bash
mvn checkstyle:check
```

Run the `mobile-runtime` unit tests without starting Appium or devices:

```bash
mvn -pl mobile-runtime test
```

Run Checkstyle through the Maven lifecycle without running tests:

```bash
mvn verify -DskipTests
```

Main config files:

- `cucumber-tests/src/test/resources/config/local-android.yml`
- `cucumber-tests/src/test/resources/config/local-ios.yml`
- `cucumber-tests/src/test/resources/config/browserstack-android.yml`
- `cucumber-tests/src/test/resources/config/browserstack-ios.yml`

**The Tutorial Pages**: 

https://www.swtestacademy.com/appium-parallel-tests-on-multiple-emulators/

http://www.swtestacademy.com/appium-parallel-tests/

https://www.swtestacademy.com/appium-cucumber-parallel-test-execution/
