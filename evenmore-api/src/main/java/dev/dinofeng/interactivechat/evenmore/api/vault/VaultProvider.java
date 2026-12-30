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
package dev.dinofeng.interactivechat.evenmore.api.vault;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.UUID;

/**
 * Pluggable backend for player virtual vault plugins (e.g. PlayerVaultsX, AxVaults, etc.).
 */
public interface VaultProvider {

    /** Unique provider ID (e.g. "playervaultx"). */
    String getId();

    /** Returns true if the backing vault plugin is enabled and hooked. */
    boolean isAvailable();

    /** Checks whether the player is allowed to share/access the given vault number. */
    boolean hasAccess(Player player, int vaultNumber);

    /** Loads a detached, read-only snapshot inventory of the specified vault, or null if missing. */
    Inventory loadSnapshot(UUID ownerUuid, int vaultNumber, String title);

}
