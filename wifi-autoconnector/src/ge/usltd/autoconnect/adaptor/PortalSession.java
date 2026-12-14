package ge.usltd.autoconnect.adaptor;
import java.net.URI;

/** Immutable attempt-local protocol state; called on both UI and WebView worker threads. */
public interface PortalSession {
    String protocol();
    boolean allows(URI uri);
    String stage(URI uri);
    /** Returns ready:<timer> or not-ready. */
    String readinessScript();
    /** Returns clicked, not-clicked or error. */
    String continueScript(boolean fast);
    /** Returns connected, failed or empty. */
    String statusScript();
}
