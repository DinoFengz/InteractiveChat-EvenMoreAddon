/*
 * This file is part of InteractiveChatDiscordSrvAddonPlus.
 *
 * Copyright (C) 2020 - 2025. LoohpJames <jamesloohp@gmail.com>
 * Copyright (C) 2020 - 2026. Contributors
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

package com.loohp.interactivechatdiscordsrvaddon.hooks;

import com.loohp.interactivechat.objectholders.ICInventoryHolder;
import com.loohp.interactivechat.utils.InventoryUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.UUID;

public final class PlayerVaultXHook {

    private static final String[] MANAGER_CLASSES = new String[] {
            "com.drtshock.playervaults.vaultmanagement.VaultManager",
            "com.drtshock.playervaults.vaultmanagement.UUIDVaultManager"
    };
    private static final String VAULT_OPERATIONS_CLASS = "com.drtshock.playervaults.vaultmanagement.VaultOperations";
    private static final String PV_ADDON_CLASS = "com.interactivechatplus.playervault.InteractiveChatPlayerVaultAddon";

    private PlayerVaultXHook() {
    }

    public static boolean isAvailable() {
        Plugin pv = Bukkit.getPluginManager().getPlugin("PlayerVaults");
        if (pv == null || !pv.isEnabled()) {
            pv = Bukkit.getPluginManager().getPlugin("PlayerVaultsX");
        }
        return pv != null && pv.isEnabled();
    }

    public static boolean hasVaultPermission(Player player, int vaultNumber) {
        if (player == null || vaultNumber < 1) {
            return false;
        }
        if (player.isOp() || player.hasPermission("playervaults.admin")) {
            return true;
        }
        try {
            Class<?> ops = Class.forName(VAULT_OPERATIONS_CLASS);
            Method checkPerms = ops.getMethod("checkPerms", org.bukkit.command.CommandSender.class, int.class);
            Object res = checkPerms.invoke(null, player, vaultNumber);
            if (res instanceof Boolean) {
                return (Boolean) res;
            }
        } catch (Throwable ignored) {
        }
        for (int i = vaultNumber; i <= Math.max(vaultNumber, 100); i++) {
            if (player.hasPermission("playervaults.amount." + i)) {
                return true;
            }
        }
        return false;
    }

    public static Inventory loadVaultSnapshot(UUID ownerUuid, int vaultNumber) {
        if (ownerUuid == null || vaultNumber < 1 || !isAvailable()) {
            return null;
        }

        // 1. Prefer InteractiveChat-PlayerVaultAddon API if installed
        try {
            Class<?> addon = Class.forName(PV_ADDON_CLASS);
            Method m = addon.getMethod("getVaultInventory", UUID.class, int.class);
            Object res = m.invoke(null, ownerUuid, vaultNumber);
            if (res instanceof Inventory) {
                return cloneToICInventory((Inventory) res);
            }
        } catch (Throwable ignored) {
        }

        // 2. Direct reflection hook into PlayerVaultsX VaultManager / UUIDVaultManager
        Object manager = getManagerInstance();
        if (manager == null) {
            return null;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(ownerUuid);
        int size = resolveVaultSize(offline);
        Inventory raw = invokeLoadVault(manager, ownerUuid, offline.getPlayer(), vaultNumber, size);
        return raw == null ? null : cloneToICInventory(raw);
    }

    private static Inventory cloneToICInventory(Inventory source) {
        int size = Math.min(54, Math.max(9, InventoryUtils.toMultipleOf9(source.getSize())));
        Inventory inv = Bukkit.createInventory(ICInventoryHolder.INSTANCE, size);
        for (int j = 0; j < Math.min(source.getSize(), size); j++) {
            ItemStack item = source.getItem(j);
            if (item != null && !item.getType().equals(Material.AIR)) {
                inv.setItem(j, item.clone());
            }
        }
        return inv;
    }

    private static int resolveVaultSize(OfflinePlayer offlinePlayer) {
        if (offlinePlayer != null) {
            try {
                Class<?> ops = Class.forName(VAULT_OPERATIONS_CLASS);
                Method getMaxVaultSize = ops.getMethod("getMaxVaultSize", OfflinePlayer.class);
                Object res = getMaxVaultSize.invoke(null, offlinePlayer);
                if (res instanceof Integer) {
                    int size = (Integer) res;
                    if (size >= 9 && size <= 54 && size % 9 == 0) {
                        return size;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return 54;
    }

    private static Object getManagerInstance() {
        for (String className : MANAGER_CLASSES) {
            try {
                Class<?> clazz = Class.forName(className);
                Method getInstance = clazz.getMethod("getInstance");
                Object instance = getInstance.invoke(null);
                if (instance != null) {
                    return instance;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static Inventory invokeLoadVault(Object manager, UUID uuid, Player onlinePlayer, int vaultNumber, int size) {
        Class<?> clazz = manager.getClass();
        String uuidStr = uuid.toString();
        try {
            Method m = clazz.getMethod("loadOtherVault", String.class, int.class, int.class);
            Object res = m.invoke(manager, uuidStr, vaultNumber, size);
            if (res instanceof Inventory) {
                return (Inventory) res;
            }
        } catch (Throwable ignored) {
        }
        try {
            Method m = clazz.getMethod("loadOtherVault", String.class, int.class, int.class, boolean.class);
            Object res = m.invoke(manager, uuidStr, vaultNumber, size, false);
            if (res instanceof Inventory) {
                return (Inventory) res;
            }
        } catch (Throwable ignored) {
        }
        if (onlinePlayer != null) {
            try {
                Method m = clazz.getMethod("loadOwnVault", Player.class, int.class, int.class);
                Object res = m.invoke(manager, onlinePlayer, vaultNumber, size);
                if (res instanceof Inventory) {
                    return (Inventory) res;
                }
            } catch (Throwable ignored) {
            }
            try {
                Method m = clazz.getMethod("getVault", Player.class, int.class);
                Object res = m.invoke(manager, onlinePlayer, vaultNumber);
                if (res instanceof Inventory) {
                    return (Inventory) res;
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            Method m = clazz.getMethod("getVault", UUID.class, int.class);
            Object res = m.invoke(manager, uuid, vaultNumber);
            if (res instanceof Inventory) {
                return (Inventory) res;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

}
