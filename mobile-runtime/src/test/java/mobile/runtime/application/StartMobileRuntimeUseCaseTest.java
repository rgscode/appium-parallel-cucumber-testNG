package mobile.runtime.application;

import mobile.runtime.config.TestConfig;
import mobile.runtime.execution.ExecutionOrchestrator;
import mobile.runtime.execution.ExecutionOrchestratorFactory;
import mobile.runtime.execution.RuntimeDevice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.testng.Assert;
import org.testng.annotations.Test;

public class StartMobileRuntimeUseCaseTest {

    @Test
    public void startsRuntimeWithFactoryCreatedOrchestrator() throws IOException {
        TestConfig config = TestConfig.load(writeConfig().toString());
        RuntimeDevice runtimeDevice = RuntimeDevice.builder()
                .settings(config.devices().get(0))
                .appiumServerUrl(java.net.URI.create("http://127.0.0.1:4723"))
                .build();
        FakeOrchestrator orchestrator = new FakeOrchestrator(List.of(runtimeDevice));
        StartMobileRuntimeUseCase useCase = new StartMobileRuntimeUseCase(new FakeFactory(orchestrator));

        MobileRuntime runtime = useCase.start(config);

        Assert.assertTrue(orchestrator.started);
        Assert.assertEquals(runtime.config(), config);
        Assert.assertEquals(runtime.devices(), List.of(runtimeDevice));
    }

    private Path writeConfig() throws IOException {
        Path configFile = Files.createTempFile("mobile-runtime-use-case-", ".yml");
        Files.writeString(configFile, """
                target: local
                devices:
                  - id: pixel
                    name: Pixel
                    platform: android
                """);
        configFile.toFile().deleteOnExit();
        return configFile;
    }

    private static class FakeFactory extends ExecutionOrchestratorFactory {
        private final ExecutionOrchestrator orchestrator;

        private FakeFactory(ExecutionOrchestrator orchestrator) {
            this.orchestrator = orchestrator;
        }

        @Override
        public ExecutionOrchestrator create(TestConfig config) {
            return orchestrator;
        }
    }

    private static class FakeOrchestrator implements ExecutionOrchestrator {
        private final List<RuntimeDevice> devices;
        private boolean started;

        private FakeOrchestrator(List<RuntimeDevice> devices) {
            this.devices = devices;
        }

        @Override
        public List<RuntimeDevice> start() {
            started = true;
            return devices;
        }

        @Override
        public void stop() {
        }
    }
}
