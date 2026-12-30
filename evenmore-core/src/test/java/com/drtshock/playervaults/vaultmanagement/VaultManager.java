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
package com.drtshock.playervaults.vaultmanagement;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.HashMap;
import java.util.Map;

/** Test double with the real class name: PlayerVaultXProvider finds PlayerVaultsX by reflection. */
public class VaultManager {

    private static final VaultManager INSTANCE = new VaultManager();

    public final Map<String, Inventory> openInventories = new HashMap<>();
    public Inventory vault;
    public Thread loadedOn;

    public static VaultManager getInstance() {
        return INSTANCE;
    }

    /** Like the real one: remembers the live vault until its owner closes it. */
    public Inventory loadOtherVault(String holder, int number, int size) {
        loadedOn = Thread.currentThread();
        openInventories.put(holder + " " + number, vault);
        return vault;
    }

    public Inventory loadOwnVault(Player player, int number, int size) {
        loadedOn = Thread.currentThread();
        return vault;
    }

}
