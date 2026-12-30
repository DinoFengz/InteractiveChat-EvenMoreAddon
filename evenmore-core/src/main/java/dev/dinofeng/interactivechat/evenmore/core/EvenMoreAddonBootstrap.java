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
package dev.dinofeng.interactivechat.evenmore.core;

import com.loohp.interactivechat.InteractiveChat;
import dev.dinofeng.interactivechat.evenmore.api.EvenMoreAddonAPI;
import dev.dinofeng.interactivechat.evenmore.core.bridge.EvenMoreChatBridge;
import dev.dinofeng.interactivechat.evenmore.core.command.EvenMoreCommand;
import dev.dinofeng.interactivechat.evenmore.core.crate.CrateModule;
import dev.dinofeng.interactivechat.evenmore.core.module.ModuleManager;
import dev.dinofeng.interactivechat.evenmore.core.snapshot.ReadOnlySnapshotManager;
import dev.dinofeng.interactivechat.evenmore.core.vault.VaultModule;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;

/**
 * Bootstrapper that wires EvenMoreAddon's open API, hot-pluggable modules,
 * read-only snapshot manager, and commands into the host JavaPlugin.
 */
public final class EvenMoreAddonBootstrap {

    private final JavaPlugin plugin;
    private EvenMoreAddonAPI api;
    private ModuleManager moduleManager;
    private ReadOnlySnapshotManager snapshotManager;
    private EvenMoreChatBridge chatBridge;
    private File configFile;
    private YamlConfiguration config;

    public EvenMoreAddonBootstrap(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        this.api = new EvenMoreAddonAPI();
        EvenMoreAddonAPI.setInstance(api);
        Bukkit.getServicesManager().register(EvenMoreAddonAPI.class, api, plugin, ServicePriority.Normal);

        loadConfig();

        this.snapshotManager = new ReadOnlySnapshotManager();
        this.chatBridge = new EvenMoreChatBridge(api, snapshotManager, () -> config.getLong("Settings.SnapshotExpireSeconds", 300L));
        this.moduleManager = new ModuleManager(plugin, api, new File(plugin.getDataFolder(), "modules"));

        Bukkit.getPluginManager().registerEvents(snapshotManager, plugin);
        Bukkit.getPluginManager().registerEvents(chatBridge, plugin);
        // Same priority as InteractiveChat, which registered first because this plugin depends on it
        Bukkit.getPluginManager().registerEvent(AsyncPlayerChatEvent.class, chatBridge, InteractiveChat.chatEventPriority, (listener, event) -> chatBridge.onChat((AsyncPlayerChatEvent) event), plugin, true);

        // Register built-in hot-pluggable modules
        moduleManager.registerBuiltin(new VaultModule(api, () -> config));
        moduleManager.registerBuiltin(new CrateModule(api, () -> config));

        if (config.getBoolean("Modules.PlayerVaultX.Enabled", true)) {
            moduleManager.enableModule("playervaultx");
        }
        if (config.getBoolean("Modules.Crates.Enabled", true)) {
            moduleManager.enableModule("crates");
        }

        // Hot-load external module JARs from modules/
        if (config.getBoolean("Settings.AutoLoadExternalModules", true)) {
            moduleManager.scanAndLoadExternalModules();
        }

        PluginCommand cmd = plugin.getCommand("ema");
        if (cmd != null) {
            EvenMoreCommand executor = new EvenMoreCommand(api, moduleManager, snapshotManager, this::reload);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        plugin.getLogger().info("[EvenMoreAddon] Open API & hot-pluggable module system ready!");
    }

    public void reload() {
        loadConfig();
        if (moduleManager.getRecord("discordsrv").isPresent()) {
            if (config.getBoolean("Modules.DiscordSRV.Enabled", true)) {
                moduleManager.reloadModule("discordsrv");
            } else {
                moduleManager.disableModule("discordsrv");
            }
        }
        if (config.getBoolean("Modules.PlayerVaultX.Enabled", true)) {
            moduleManager.reloadModule("playervaultx");
        } else {
            moduleManager.disableModule("playervaultx");
        }
        if (config.getBoolean("Modules.Crates.Enabled", true)) {
            moduleManager.reloadModule("crates");
        } else {
            moduleManager.disableModule("crates");
        }
        for (ModuleManager.ModuleRecord rec : moduleManager.getRecords()) {
            if (rec.isExternal() && rec.isEnabled()) {
                moduleManager.reloadModule(rec.getModule().getId());
            }
        }
    }

    public void disable() {
        if (moduleManager != null) {
            moduleManager.disableAll();
        }
        if (chatBridge != null) {
            chatBridge.clearCache();
        }
        if (snapshotManager != null) {
            snapshotManager.clear();
        }
        try {
            Bukkit.getServicesManager().unregisterAll(plugin);
        } catch (Throwable ignored) {
        }
        EvenMoreAddonAPI.setInstance(null);
    }

    private void loadConfig() {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        this.configFile = new File(plugin.getDataFolder(), "evenmore.yml");
        if (!configFile.exists()) {
            try (InputStream is = plugin.getResource("evenmore.yml")) {
                if (is != null) {
                    Files.copy(is, configFile.toPath());
                }
            } catch (Throwable ignored) {
            }
        }
        this.config = YamlConfiguration.loadConfiguration(configFile);
    }

    public EvenMoreAddonAPI getApi() {
        return api;
    }

    public ModuleManager getModuleManager() {
        return moduleManager;
    }

    public ReadOnlySnapshotManager getSnapshotManager() {
        return snapshotManager;
    }

    public EvenMoreChatBridge getChatBridge() {
        return chatBridge;
    }

    public YamlConfiguration getConfig() {
        return config;
    }

}
