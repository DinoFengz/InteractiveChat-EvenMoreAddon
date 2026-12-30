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
