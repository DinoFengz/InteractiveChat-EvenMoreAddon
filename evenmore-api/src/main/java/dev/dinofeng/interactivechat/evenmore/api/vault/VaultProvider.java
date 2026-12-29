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
