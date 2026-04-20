package mobile.runtime.port;

import mobile.runtime.shell.CommandResult;
import java.time.Duration;
import java.util.List;

/**
 * Interface for executing system commands.
 */
public interface CommandExecutor {

    /**
     * Executes a command represented as a list of strings.
     *
     * @param command the command and its arguments
     * @param timeout the maximum time to wait for completion
     * @return the result of the command execution
     */
    CommandResult run(List<String> command, Duration timeout);

    /**
     * Executes a single command string.
     *
     * @param command the command string
     * @param timeout the maximum time to wait for completion
     * @return the result of the command execution
     */
    CommandResult run(String command, Duration timeout);
}
