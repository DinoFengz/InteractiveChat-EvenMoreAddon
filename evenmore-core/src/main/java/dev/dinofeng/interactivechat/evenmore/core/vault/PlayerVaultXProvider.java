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
package dev.dinofeng.interactivechat.evenmore.core.vault;

import com.loohp.interactivechat.InteractiveChat;
import com.loohp.interactivechat.libs.com.loohp.platformscheduler.Scheduler;
import dev.dinofeng.interactivechat.evenmore.api.vault.VaultProvider;
import dev.dinofeng.interactivechat.evenmore.core.snapshot.ReadOnlySnapshotManager;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Reflection bridge to PlayerVaultsX / PlayerVaults.
 */
public final class PlayerVaultXProvider implements VaultProvider {

    private static final String[] MANAGER_CLASSES = new String[] {
            "com.drtshock.playervaults.vaultmanagement.VaultManager",
            "com.drtshock.playervaults.vaultmanagement.UUIDVaultManager"
    };
    private static final String VAULT_OPERATIONS_CLASS = "com.drtshock.playervaults.vaultmanagement.VaultOperations";

    @Override
    public String getId() {
        return "playervaultx";
    }

    @Override
    public boolean isAvailable() {
        Plugin pv = Bukkit.getPluginManager().getPlugin("PlayerVaults");
        if (pv == null || !pv.isEnabled()) {
            pv = Bukkit.getPluginManager().getPlugin("PlayerVaultsX");
        }
        return pv != null && pv.isEnabled() && getManagerInstance() != null;
    }

    @Override
    public boolean hasAccess(Player player, int vaultNumber) {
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

    @Override
    public Inventory loadSnapshot(UUID ownerUuid, int vaultNumber, String title) {
        Player owner = ownerUuid == null ? null : Bukkit.getPlayer(ownerUuid);
        if (owner == null || vaultNumber < 1) {
            return null;
        }
        try {
            // PlayerVaultsX is not thread-safe and chat is async: load and copy on the server thread.
            // The wait is bounded, so a frozen server thread costs the preview, never a deadlock.
            return CompletableFuture.supplyAsync(
                    () -> copyVault(owner, vaultNumber, title),
                    task -> Scheduler.executeOrScheduleSync(InteractiveChat.plugin, task, owner)
            ).get(1, TimeUnit.SECONDS);
        } catch (Exception e) {
            return null;
        }
    }

    private Inventory copyVault(Player owner, int vaultNumber, String title) {
        Object manager = getManagerInstance();
        if (manager == null) {
            return null;
        }
        Inventory raw = invokeLoadVault(manager, owner, vaultNumber, resolveVaultSize(owner));
        return raw == null ? null : ReadOnlySnapshotManager.createReadOnlyClone(raw, title, "pv:" + owner.getUniqueId() + ":" + vaultNumber);
    }

    private int resolveVaultSize(OfflinePlayer offlinePlayer) {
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
            Player online = offlinePlayer.getPlayer();
            if (online != null) {
                for (int rows = 6; rows >= 1; rows--) {
                    if (online.hasPermission("playervaults.size." + rows)) {
                        return rows * 9;
                    }
                }
            }
        }
        return 54;
    }

    private Object getManagerInstance() {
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

    /** Never use loadOtherVault here: it keeps the live vault in PlayerVaultsX's open list, which can dupe items. */
    private Inventory invokeLoadVault(Object manager, Player owner, int vaultNumber, int size) {
        Class<?> clazz = manager.getClass();
        try {
            Method m = clazz.getMethod("loadOwnVault", Player.class, int.class, int.class);
            Object res = m.invoke(manager, owner, vaultNumber, size);
            if (res instanceof Inventory) {
                return (Inventory) res;
            }
        } catch (Throwable ignored) {
        }
        try {
            Method m = clazz.getMethod("getVault", Player.class, int.class);
            Object res = m.invoke(manager, owner, vaultNumber);
            if (res instanceof Inventory) {
                return (Inventory) res;
            }
        } catch (Throwable ignored) {
        }
        try {
            Method m = clazz.getMethod("getVault", UUID.class, int.class);
            Object res = m.invoke(manager, owner.getUniqueId(), vaultNumber);
            if (res instanceof Inventory) {
                return (Inventory) res;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

}
