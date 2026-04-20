# mobile-runtime

`mobile-runtime` is the framework module responsible for preparing mobile
execution environments before Cucumber/TestNG starts the scenarios.

It supports local Android/iOS orchestration and remote BrowserStack execution.
The module owns runtime configuration parsing, preflight validation, device
startup, Appium server startup, Android APK installation, BrowserStack app
resolution and runtime device handoff.

## Responsibilities

- Resolve the execution config from system properties or TestNG XML flags.
- Load YAML runtime configuration into immutable settings.
- Validate local prerequisites before starting tests.
- Start and stop local Android emulators and iOS simulators.
- Start one Appium server per runtime device when configured.
- Install selected Android APKs before local Android sessions.
- Build BrowserStack capabilities and upload apps when needed.
- Expose ready `RuntimeDevice` instances to the test module.

## Architecture

The module uses a pragmatic Clean Architecture layout with tactical DDD
concepts. It avoids heavyweight DDD patterns that are not useful here, such as
repositories or domain events.

Package overview:

```text
mobile.runtime
  application    use cases and runtime facade
  domain         immutable domain objects and enums
  config         YAML/TestNG config parsing
  execution      orchestrator contracts and runtime devices
  device         local device managers
  appium         Appium server adapter
  apk            Android APK selection and installation
  browserstack   BrowserStack adapter
  shell          local command adapter
  port           technology-facing ports
  preflight      prerequisite validation
  testng         TestNG integration
  exception      runtime exceptions with actionable messages
```

## Domain Model

The domain package contains the vocabulary used by orchestration rules:

- `DeviceProfile`: immutable mobile device description.
- `MobilePlatform`: supported platforms, currently `android` and `ios`.
- `DeviceMode`: local/physical mode, such as `emulator` and `simulator`.
- `ExecutionTarget`: supported execution targets, currently `local` and
  `browserstack`.

`DeviceProfile` uses a Fluent Builder because device definitions have many
optional fields:

```java
DeviceProfile profile = DeviceProfile.builder()
    .id("pixel7")
    .name("Pixel 7 API 35")
    .platform(MobilePlatform.ANDROID)
    .mode(DeviceMode.EMULATOR)
    .udid("emulator-5554")
    .systemPort(8200)
    .build();
```

The public `TestConfig.DeviceSettings` API is still kept for compatibility with
the test module, but internally it delegates to `DeviceProfile`.

## Application Layer

The application package coordinates high-level use cases:

- `StartMobileRuntimeUseCase`: creates the correct orchestrator and starts the
  runtime.
- `StopMobileRuntimeUseCase`: stops managed runtime resources.
- `MobileRuntime`: immutable result of a started runtime, containing config,
  orchestrator and ready devices.

`TestEnvironment` remains the static bridge used by TestNG/Cucumber, but it now
delegates orchestration to the application layer.

## Local Execution Flow

For `target: local`, the runtime performs this sequence:

1. Load YAML configuration.
2. Run preflight checks for required binaries and platform constraints.
3. Ensure each configured local device is ready.
4. Install selected Android APKs on Android devices.
5. Start or reuse Appium servers.
6. Return ready `RuntimeDevice` instances to the test runner.
7. Stop managed Appium/device processes after the suite.

Example config:

```yaml
target: local
threadCount: 1

orchestration:
  manageAppium: true
  manageDevices: true
  shutdownAfterRun: true
  startupTimeoutSeconds: 180

appium:
  host: 127.0.0.1
  port: auto
  basePath: /
  binary: appium

android:
  sdkRoot: ${ANDROID_HOME:}
  createAvdIfMissing: true
  headless: true
  systemImage: system-images;android-35;google_apis;x86_64
  deviceProfile: pixel_7

devices:
  - id: pixel7
    name: Pixel 7 API 35
    platform: android
    mode: emulator
    udid: emulator-5554
    avdName: Pixel_7_API_35
    platformVersion: "15"
    systemPort: 8200
```

Run:

```bash
mvn test -Dconfig=src/test/resources/config/local-android.yml
```

## BrowserStack Flow

For `target: browserstack`, the runtime does not start local devices or Appium.
It validates credentials, resolves the app reference, builds capabilities and
returns BrowserStack-backed `RuntimeDevice` objects.

Example:

```yaml
target: browserstack

browserstack:
  userName: ${BROWSERSTACK_USERNAME:}
  accessKey: ${BROWSERSTACK_ACCESS_KEY:}
  hubUrl: https://hub.browserstack.com/wd/hub
  app: ${BROWSERSTACK_APP:}

devices:
  - name: Google Pixel 8
    platform: android
    platformVersion: "14.0"
```

Run:

```bash
mvn test -Dconfig=src/test/resources/config/browserstack-android.yml
```

## Android APK Installation

Local Android execution scans APKs recursively from:

```text
cucumber-tests/src/test/resources/Android/Apk
```

When multiple versions are found, the default policy installs only the latest
version. The policy is controlled by:

```text
cucumber-tests/src/test/resources/config/android-apk-installation.properties
```

Useful overrides:

```bash
mvn test -Dapk.install.includePreviousVersions=true -Dapk.install.previousVersions=3
mvn test -Dapk.install.versionOverride=8.1,8.0
```

## Logging

The module uses SLF4J. It depends on `slf4j-api`; the final application or test
module provides the logging backend. In this project, tests use
`slf4j-simple`.

Logging levels:

- `info`: lifecycle events, selected configs, device startup, Appium startup,
  APK installation and BrowserStack preparation.
- `warn`: recoverable or expected operational issues, such as missing optional
  APK directories or cleanup commands that fail safely.
- `debug`: command execution, selected adapters and repeated start/stop calls.
- `error`: unrecoverable failures before throwing exceptions.

Secrets are not logged. BrowserStack credentials are validated, but access keys
are never printed.

## Maven Commands

Run unit tests for this module:

```bash
mvn -pl mobile-runtime test
```

Run Checkstyle:

```bash
mvn checkstyle:check
```

Run lifecycle verification without device tests:

```bash
mvn verify -DskipTests
```

Analyze dependencies:

```bash
mvn dependency:analyze
```
