package mobile.runtime.shell;

import mobile.runtime.exception.LocalEnvironmentException;
import mobile.runtime.port.CommandExecutor;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Implementation of CommandExecutor that runs commands on the local operating system.
 * It handles process creation, timeout management, and error reporting.
 */
public class CommandRunner implements CommandExecutor {
    private static final Logger LOGGER = LoggerFactory.getLogger(CommandRunner.class);

    /**
     * Executes a command represented as a list of strings with a specified timeout.
     *
     * @param command the command and its arguments to execute
     * @param timeout the maximum time to wait for the command to complete
     * @return a CommandResult containing the exit code and combined stdout/stderr
     * @throws LocalEnvironmentException if the command executable is missing
     * @throws IllegalStateException if the thread is interrupted while waiting
     */
    @Override
    public CommandResult run(List<String> command, Duration timeout) {
        LOGGER.debug("Executing local command: {}", String.join(" ", command));
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.redirectErrorStream(true);
        try {
            Process process = builder.start();
            boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                LOGGER.warn("Local command timed out after {} ms: {}", timeout.toMillis(), String.join(" ", command));
                return new CommandResult(124, "Command timed out: " + String.join(" ", command));
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            LOGGER.debug("Local command finished with exit code {}: {}", process.exitValue(), command.get(0));
            return new CommandResult(process.exitValue(), output);
        } catch (IOException e) {
            LOGGER.error("Could not execute local command '{}'", String.join(" ", command), e);
            throw commandFailure(command, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOGGER.error("Interrupted while executing local command '{}'", String.join(" ", command), e);
            throw new IllegalStateException("Interrupted while executing command: " + String.join(" ", command), e);
        }
    }

    /**
     * Executes a single command string with a specified timeout.
     *
     * @param command the command string to execute
     * @param timeout the maximum time to wait for the command to complete
     * @return a CommandResult containing the exit code and output
     */
    @Override
    public CommandResult run(String command, Duration timeout) {
        return run(List.of(command), timeout);
    }

    /**
     * Creates a LocalEnvironmentException for a command execution failure.
     *
     * @param command the command that failed to execute
     * @param cause the underlying IOException
     * @return a RuntimeException with a detailed error message
     */
    private RuntimeException commandFailure(List<String> command, IOException cause) {
        String executable = command.isEmpty() ? "<empty>" : command.get(0);
        String message = System.lineSeparator()
                + "Could not execute local command." + System.lineSeparator()
                + System.lineSeparator()
                + "Command: " + String.join(" ", command) + System.lineSeparator()
                + "Missing executable: " + executable + System.lineSeparator()
                + System.lineSeparator()
                + "Run the test preflight checks by starting the suite again after installing the missing binary, "
                + "or set the corresponding path in the YAML config." + System.lineSeparator();
        return new LocalEnvironmentException(message, cause);
    }
}
