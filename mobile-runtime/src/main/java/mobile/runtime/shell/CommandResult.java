package mobile.runtime.shell;

/**
 * Represents the result of an executed system command.
 *
 * @param exitCode the exit code returned by the process
 * @param output the combined stdout and stderr output of the process
 */
public record CommandResult(int exitCode, String output) {

    /**
     * @return true if the command finished with exit code 0
     */
    public boolean isSuccess() {
        return exitCode == 0;
    }
}
