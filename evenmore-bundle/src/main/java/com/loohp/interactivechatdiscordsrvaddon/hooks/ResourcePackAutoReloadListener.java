/*
 * This file is part of InteractiveChat-EvenMoreAddon.
 *
 * Copyright (C) 2020 - 2025. LoohpJames <jamesloohp@gmail.com>
 * Copyright (C) 2020 - 2025. Contributors
 * Copyright (C) 2026. DinoFeng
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

import com.loohp.interactivechat.libs.com.loohp.platformscheduler.Scheduler;
import com.loohp.interactivechatdiscordsrvaddon.InteractiveChatDiscordSrvAddon;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Listens via reflection for Nexo and ItemsAdder resource pack generation / reload
 * events and automatically triggers a debounced texture reload in InteractiveChat-EvenMoreAddon.
 */
public final class ResourcePackAutoReloadListener implements Listener {

    private static final String[] PACK_EVENTS = new String[] {
            "com.nexomc.nexo.api.events.resourcepack.NexoPackFinishedEvent",
            "com.nexomc.nexo.api.events.resourcepack.NexoPackUploadEvent",
            "dev.lone.itemsadder.api.Events.ItemsAdderLoadDataEvent",
            "dev.lone.itemsadder.api.Events.ItemsAdderPackCompressedEvent"
    };

    private static final long DEBOUNCE_MS = 3000L;

    private final InteractiveChatDiscordSrvAddon plugin;
    private final AtomicBoolean reloadScheduled = new AtomicBoolean(false);
    private volatile long lastTriggerMs = 0L;

    public ResourcePackAutoReloadListener(InteractiveChatDiscordSrvAddon plugin) {
        this.plugin = plugin;
    }

    public int registerAll() {
        int count = 0;
        for (String eventClassName : PACK_EVENTS) {
            if (tryRegisterEvent(plugin, eventClassName)) {
                count++;
            }
        }
        return count;
    }

    @SuppressWarnings("unchecked")
    private boolean tryRegisterEvent(Plugin owner, String eventClassName) {
        try {
            Class<?> rawClass = Class.forName(eventClassName);
            if (!Event.class.isAssignableFrom(rawClass)) {
                return false;
            }
            Class<? extends Event> eventClass = (Class<? extends Event>) rawClass;
            Bukkit.getPluginManager().registerEvent(
                    eventClass,
                    this,
                    EventPriority.MONITOR,
                    (listener, event) -> scheduleReload(eventClass.getSimpleName()),
                    owner,
                    true
            );
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void scheduleReload(String eventName) {
        if (!plugin.autoReloadOnCustomPackUpdate) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastTriggerMs < DEBOUNCE_MS) {
            return;
        }
        if (!reloadScheduled.compareAndSet(false, true)) {
            return;
        }
        lastTriggerMs = now;
        Scheduler.runTaskLaterAsynchronously(plugin, () -> {
            try {
                if (!plugin.isEnabled()) {
                    return;
                }
                Bukkit.getConsoleSender().sendMessage(ChatColor.AQUA
                        + "[ICDiscordSrvAddon] Detected " + eventName
                        + ", automatically reloading resource pack textures...");
                plugin.reloadTextures(false, false);
            } finally {
                reloadScheduled.set(false);
            }
        }, 40L);
    }

}
