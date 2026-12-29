package dev.dinofeng.interactivechat.evenmore.api.crate;

import org.bukkit.inventory.ItemStack;

/**
 * Represents a single reward preview inside a crate.
 */
public final class CrateRewardInfo {

    private final String id;
    private final String displayName;
    private final double chance;
    private final ItemStack previewItem;

    public CrateRewardInfo(String id, String displayName, double chance, ItemStack previewItem) {
        this.id = id;
        this.displayName = displayName;
        this.chance = chance;
        this.previewItem = previewItem;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public double getChance() {
        return chance;
    }

    public ItemStack getPreviewItem() {
        return previewItem;
    }

}
