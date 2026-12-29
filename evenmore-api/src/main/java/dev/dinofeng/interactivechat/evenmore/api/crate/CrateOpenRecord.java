package dev.dinofeng.interactivechat.evenmore.api.crate;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * Normalized payload emitted when a player opens a crate and wins a reward.
 */
public final class CrateOpenRecord {

    private final String providerId;
    private final UUID playerUuid;
    private final String playerName;
    private final String crateId;
    private final String crateName;
    private final String rewardName;
    private final double chance;
    private final ItemStack rewardItem;

    public CrateOpenRecord(String providerId, UUID playerUuid, String playerName, String crateId, String crateName, String rewardName, double chance, ItemStack rewardItem) {
        this.providerId = providerId;
        this.playerUuid = playerUuid;
        this.playerName = playerName;
        this.crateId = crateId;
        this.crateName = crateName;
        this.rewardName = rewardName;
        this.chance = chance;
        this.rewardItem = rewardItem;
    }

    public String getProviderId() {
        return providerId;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public String getCrateId() {
        return crateId;
    }

    public String getCrateName() {
        return crateName;
    }

    public String getRewardName() {
        return rewardName;
    }

    public double getChance() {
        return chance;
    }

    public ItemStack getRewardItem() {
        return rewardItem;
    }

}
