package ge.usltd.autoconnect.adaptor;
import java.net.URI;

/** API v1: trusted, bundled adaptors. The core owns Android networking and lifecycle. */
public interface PortalAdaptor {
    int API_VERSION = 1;
    String id();
    String displayName();
    default int apiVersion() { return API_VERSION; }
    boolean matchesNetwork(String ssid, boolean open);
    boolean isPortal(URI uri);
    /** Create fresh, attempt-local state; throw UnsupportedOperationException for an unsupported protocol. */
    PortalSession openSession(URI redirect);
}
