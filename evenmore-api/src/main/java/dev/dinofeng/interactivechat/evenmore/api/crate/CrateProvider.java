package dev.dinofeng.interactivechat.evenmore.api.crate;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Pluggable backend for crate plugins (ExcellentCrates, CrazyCrates, CrateReloaded, custom plugins).
 */
public interface CrateProvider {

    /** Unique provider ID (e.g. "excellentcrates", "crazycrates", "cratereloaded"). */
    String getId();

    /** Returns true if the backing crate plugin is enabled and accessible. */
    boolean isAvailable();

    /** Returns all known crate IDs. */
    List<String> getCrateIds();

    /** Looks up normalized metadata and rewards for a crate ID. */
    Optional<CrateInfo> getCrate(String crateId);

    /** Returns how many virtual keys a player has for the specified crate ID (0 if unsupported/none). */
    default int getVirtualKeyCount(UUID playerUuid, String crateId) {
        return 0;
    }

    /** Returns a map of crateId -> virtual key count for a player. */
    default Map<String, Integer> getAllVirtualKeys(UUID playerUuid) {
        return Collections.emptyMap();
    }

}
