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
package dev.dinofeng.interactivechat.evenmore.core.snapshot;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stores detached, read-only inventory snapshots for clickable chat previews.
 * All clicks and drags inside preview GUIs are cancelled to prevent item duping.
 */
public final class ReadOnlySnapshotManager implements Listener {

    public static final class PreviewHolder implements InventoryHolder {
        private final String sourceId;
        private Inventory inventory;

        public PreviewHolder(String sourceId) {
            this.sourceId = sourceId;
        }

        public String getSourceId() {
            return sourceId;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private static final class Entry {
        final Inventory inventory;
        final long expiresAt;

        Entry(Inventory inventory, long expiresAt) {
            this.inventory = inventory;
            this.expiresAt = expiresAt;
        }
    }

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    public static Inventory createReadOnlyClone(Inventory source, String title, String sourceId) {
        if (source == null) {
            return null;
        }
        int size = normalizeSize(source.getSize());
        PreviewHolder holder = new PreviewHolder(sourceId);
        Inventory clone = Bukkit.createInventory(holder, size, title == null ? "" : title);
        holder.setInventory(clone);
        ItemStack[] contents = source.getContents();
        for (int i = 0; i < Math.min(contents.length, size); i++) {
            if (contents[i] != null) {
                clone.setItem(i, contents[i].clone());
            }
        }
        return clone;
    }

    public static Inventory createReadOnlyInventory(int size, String title, String sourceId) {
        int normalized = normalizeSize(size);
        PreviewHolder holder = new PreviewHolder(sourceId);
        Inventory inv = Bukkit.createInventory(holder, normalized, title == null ? "" : title);
        holder.setInventory(inv);
        return inv;
    }

    public static int normalizeSize(int rawSize) {
        if (rawSize <= 0) {
            return 27;
        }
        int rounded = ((rawSize + 8) / 9) * 9;
        return Math.min(54, Math.max(9, rounded));
    }

    public String store(Inventory snapshot, String title, long ttlSeconds) {
        cleanupExpired();
        // The click guard only knows PreviewHolder, so any other inventory (from the open API) is copied first
        if (!(snapshot.getHolder() instanceof PreviewHolder)) {
            snapshot = createReadOnlyClone(snapshot, title, "api");
        }
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        long expiresAt = System.currentTimeMillis() + Math.max(10L, ttlSeconds) * 1000L;
        entries.put(id, new Entry(snapshot, expiresAt));
        return id;
    }

    public Inventory get(String id) {
        if (id == null) {
            return null;
        }
        Entry entry = entries.get(id);
        if (entry == null) {
            return null;
        }
        if (System.currentTimeMillis() > entry.expiresAt) {
            entries.remove(id);
            return null;
        }
        return entry.inventory;
    }

    public boolean open(Player viewer, String id) {
        Inventory inv = get(id);
        if (inv == null || viewer == null) {
            return false;
        }
        viewer.openInventory(inv);
        return true;
    }

    public void cleanupExpired() {
        long now = System.currentTimeMillis();
        entries.entrySet().removeIf(e -> now > e.getValue().expiresAt);
    }

    /** Also closes open previews: once the plugin is unloaded nothing cancels clicks in them any more. */
    public void clear() {
        entries.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof PreviewHolder) {
                player.closeInventory();
            }
        }
    }

    public int size() {
        cleanupExpired();
        return entries.size();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof PreviewHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof PreviewHolder) {
            event.setCancelled(true);
        }
    }

}
