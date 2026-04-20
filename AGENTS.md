# Repository Guidelines

## Project Structure & Module Organization

This is a Maven reactor with three modules. `mobile-runtime/` contains local and
remote mobile orchestration, domain objects, Appium, APK, BrowserStack, shell,
TestNG integration, and its own unit tests. `allure/` contains reusable Allure
reporting helpers. `cucumber-tests/` contains Cucumber features, steps, screens,
runner, TestNG XML, runtime configs, and APK assets under
`src/test/resources/Android/Apk`.

Key config files live in `cucumber-tests/src/test/resources/config`, including
`local-android.yml`, `local-ios.yml`, `browserstack-android.yml`, and
`browserstack-ios.yml`.

## Build, Test, and Development Commands

Use Maven from the repository root:

```bash
mvn -pl mobile-runtime test
mvn -pl cucumber-tests -am -DskipTests test
mvn checkstyle:check
mvn verify -DskipTests
mvn dependency:analyze
```

`mobile-runtime test` runs unit tests only and does not start devices. The
`cucumber-tests` command compiles the full test module and required modules
without executing device tests. `mvn test` starts the TestNG suite and may boot
configured local devices or use BrowserStack.

## Coding Style & Naming Conventions

Java targets release 17. Keep code in English, use descriptive class names, and
prefer immutable domain objects. The project uses Maven Checkstyle with
`google_checks.xml`; run `mvn checkstyle:check` before submitting changes.
Existing code uses 4-space indentation, so keep edits consistent with the
surrounding file. Use SLF4J for logs and never log secrets.

## Testing Guidelines

Unit tests use TestNG and live under `src/test/java`. Name tests with the
`*Test.java` suffix and keep them independent from Appium, emulators, and
BrowserStack unless explicitly testing integration. Add focused tests for config
parsing, domain rules, selection policies, and use cases.

## Commit & Pull Request Guidelines

No repository-specific Git history is available here, so use concise,
imperative commit messages, for example `Add mobile runtime domain builders`.
Pull requests should include a clear description, affected modules, validation
commands, and any device or BrowserStack assumptions. Include Allure report or
screenshot evidence when changing UI test behavior.

## Security & Configuration Tips

Do not commit credentials. Use `BROWSERSTACK_USERNAME`,
`BROWSERSTACK_ACCESS_KEY`, and `BROWSERSTACK_APP` for BrowserStack values.
Keep local SDK paths and device-specific overrides in environment variables or
local run configs, not shared YAML unless they are portable defaults.
