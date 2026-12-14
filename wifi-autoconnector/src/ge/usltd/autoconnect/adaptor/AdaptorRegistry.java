package ge.usltd.autoconnect.adaptor;
import java.net.URI;
import java.util.*;
import ge.usltd.autoconnect.adaptor.tbilisi.TbilisiLovesYouAdaptor;

/** Explicit registration; no external APKs or downloaded executable code. */
public final class AdaptorRegistry {
    private static final List<PortalAdaptor> ADAPTORS = Collections.unmodifiableList(
        Arrays.asList(new TbilisiLovesYouAdaptor()));
    private AdaptorRegistry() {}
    public static List<PortalAdaptor> all() { return ADAPTORS; }
    public static PortalAdaptor find(String ssid, boolean open) {
        if (ssid == null || !open) return null;
        if (ssid.length() >= 2 && ssid.startsWith("\"") && ssid.endsWith("\""))
            ssid = ssid.substring(1, ssid.length() - 1);
        for (PortalAdaptor a : ADAPTORS) if (a.matchesNetwork(ssid, open)) return a;
        return null;
    }
    public static URI parse(String value) {
        try { return value == null ? null : URI.create(value); }
        catch (IllegalArgumentException ex) { return null; }
    }
    public static String displayNames() {
        StringBuilder names = new StringBuilder();
        for (PortalAdaptor a : ADAPTORS) {
            if (names.length() > 0) names.append(" · ");
            names.append(a.displayName());
        }
        return names.toString();
    }
}
