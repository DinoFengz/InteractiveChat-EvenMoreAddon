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
