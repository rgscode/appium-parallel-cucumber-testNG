package mobile.runtime.device;

/**
 * Represents a local device that has been started or ensured to be ready.
 *
 * @param process the OS process of the device (e.g., emulator or simulator process), or null if not applicable
 * @param managedByFramework true if the device lifecycle is managed by this framework, false otherwise
 */
public record StartedLocalDevice(Process process, boolean managedByFramework) {
}
