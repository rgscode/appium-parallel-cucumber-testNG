package mobile.runtime.appium;

import java.io.IOException;
import java.net.ServerSocket;

/**
 * Utility for allocating available network ports.
 */
public class PortAllocator {

    /**
     * Allocates a port. If a specific port is requested (greater than 0), it returns that port.
     * Otherwise, it finds and returns an available local port.
     *
     * @param requestedPort the port number requested, or 0 to allocate any free port
     * @return the allocated port number
     * @throws IllegalStateException if a free port cannot be allocated
     */
    public int allocate(int requestedPort) {
        if (requestedPort > 0) {
            return requestedPort;
        }
        try (ServerSocket socket = new ServerSocket(0)) {
            socket.setReuseAddress(true);
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("Could not allocate a free local port", e);
        }
    }
}
