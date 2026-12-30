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
