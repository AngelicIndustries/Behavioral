package industries.angelic.behavioral.network;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** The latest banners received from the server. Written from the network thread. */
public final class BannerView {

    private static final long STALE_AFTER_MILLIS = 1000;

    private static volatile Map<Integer, List<String>> banners = Collections.emptyMap();
    private static volatile long receivedAt;

    private BannerView() {}

    static void replace(Map<Integer, List<String>> newBanners) {
        banners = newBanners;
        receivedAt = System.currentTimeMillis();
    }

    /** The banner lines for an entity, or null when there are none or the server stopped sending. */
    public static List<String> get(int entityId) {
        if (System.currentTimeMillis() - receivedAt > STALE_AFTER_MILLIS) {
            return null;
        }
        return banners.get(entityId);
    }
}
