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
