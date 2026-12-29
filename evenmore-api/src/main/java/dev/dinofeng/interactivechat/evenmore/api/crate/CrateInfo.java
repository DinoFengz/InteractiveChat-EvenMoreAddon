package dev.dinofeng.interactivechat.evenmore.api.crate;

import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.List;

/**
 * Normalized crate summary across different crate plugins.
 */
public final class CrateInfo {

    private final String providerId;
    private final String id;
    private final String displayName;
    private final ItemStack icon;
    private final List<CrateRewardInfo> rewards;

    public CrateInfo(String providerId, String id, String displayName, ItemStack icon, List<CrateRewardInfo> rewards) {
        this.providerId = providerId;
        this.id = id;
        this.displayName = displayName;
        this.icon = icon;
        this.rewards = rewards == null ? Collections.emptyList() : Collections.unmodifiableList(rewards);
    }

    public String getProviderId() {
        return providerId;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public ItemStack getIcon() {
        return icon;
    }

    public List<CrateRewardInfo> getRewards() {
        return rewards;
    }

}
