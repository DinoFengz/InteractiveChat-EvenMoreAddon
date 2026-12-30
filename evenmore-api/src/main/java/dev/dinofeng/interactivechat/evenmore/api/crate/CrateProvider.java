/*
 * This file is part of InteractiveChat-EvenMoreAddon.
 *
 * Copyright (C) 2026. DinoFeng
 * Copyright (C) 2026. Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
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
