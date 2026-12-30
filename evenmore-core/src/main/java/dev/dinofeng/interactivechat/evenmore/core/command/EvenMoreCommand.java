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
package dev.dinofeng.interactivechat.evenmore.core.command;

import dev.dinofeng.interactivechat.evenmore.api.EvenMoreAddonAPI;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateProvider;
import dev.dinofeng.interactivechat.evenmore.api.vault.VaultProvider;
import dev.dinofeng.interactivechat.evenmore.core.module.ModuleManager;
import dev.dinofeng.interactivechat.evenmore.core.snapshot.ReadOnlySnapshotManager;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Management & preview command for InteractiveChat-EvenMoreAddon (/ema).
 */
public final class EvenMoreCommand implements CommandExecutor, TabCompleter {

    private final EvenMoreAddonAPI api;
    private final ModuleManager moduleManager;
    private final ReadOnlySnapshotManager snapshotManager;
    private final Runnable reloadAction;

    public EvenMoreCommand(EvenMoreAddonAPI api, ModuleManager moduleManager, ReadOnlySnapshotManager snapshotManager, Runnable reloadAction) {
        this.api = api;
        this.moduleManager = moduleManager;
        this.snapshotManager = snapshotManager;
        this.reloadAction = reloadAction;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 2 && args[0].equalsIgnoreCase("view")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(ChatColor.RED + "Only players can open inventory previews.");
                return true;
            }
            if (!snapshotManager.open((Player) sender, args[1])) {
                sender.sendMessage(ChatColor.RED + "That preview snapshot has expired.");
            }
            return true;
        }

        if (!sender.hasPermission("interactivechat.evenmore.admin")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            sendStatus(sender);
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {
            reloadAction.run();
            sender.sendMessage(ChatColor.GREEN + "[EvenMoreAddon] Reloaded config and active modules!");
            return true;
        }

        if (args[0].equalsIgnoreCase("module") && args.length >= 2) {
            String action = args[1].toLowerCase();
            switch (action) {
                case "list":
                    sendModuleList(sender);
                    return true;
                case "scan":
                    List<String> loaded = moduleManager.scanAndLoadExternalModules();
                    if (loaded.isEmpty()) {
                        sender.sendMessage(ChatColor.YELLOW + "[EvenMoreAddon] No new external module jars found in modules/.");
                    } else {
                        sender.sendMessage(ChatColor.GREEN + "[EvenMoreAddon] Hot-loaded modules: " + String.join(", ", loaded));
                    }
                    return true;
                case "enable":
                    if (args.length < 3) {
                        sender.sendMessage(ChatColor.RED + "Usage: /ema module enable <id>");
                        return true;
                    }
                    boolean enabled = moduleManager.enableModule(args[2]);
                    sender.sendMessage(enabled
                            ? ChatColor.GREEN + "[EvenMoreAddon] Enabled module: " + args[2]
                            : ChatColor.RED + "[EvenMoreAddon] Could not enable module: " + args[2]);
                    return true;
                case "disable":
                    if (args.length < 3) {
                        sender.sendMessage(ChatColor.RED + "Usage: /ema module disable <id>");
                        return true;
                    }
                    boolean disabled = moduleManager.disableModule(args[2]);
                    sender.sendMessage(disabled
                            ? ChatColor.GREEN + "[EvenMoreAddon] Disabled module: " + args[2]
                            : ChatColor.RED + "[EvenMoreAddon] Could not disable module: " + args[2]);
                    return true;
                case "reload":
                    if (args.length < 3) {
                        sender.sendMessage(ChatColor.RED + "Usage: /ema module reload <id>");
                        return true;
                    }
                    boolean reloaded = moduleManager.reloadModule(args[2]);
                    sender.sendMessage(reloaded
                            ? ChatColor.GREEN + "[EvenMoreAddon] Hot-reloaded module: " + args[2]
                            : ChatColor.RED + "[EvenMoreAddon] Could not reload module: " + args[2]);
                    return true;
                case "unload":
                    if (args.length < 3) {
                        sender.sendMessage(ChatColor.RED + "Usage: /ema module unload <id>");
                        return true;
                    }
                    boolean unloaded = moduleManager.unloadExternalModule(args[2]);
                    sender.sendMessage(unloaded
                            ? ChatColor.GREEN + "[EvenMoreAddon] Unloaded external module: " + args[2]
                            : ChatColor.RED + "[EvenMoreAddon] Module not found or is built-in: " + args[2]);
                    return true;
                default:
                    break;
            }
        }

        sender.sendMessage(ChatColor.GOLD + "EvenMoreAddon Commands:");
        sender.sendMessage(ChatColor.YELLOW + "  /ema status" + ChatColor.GRAY + " - Show hooked providers & modules");
        sender.sendMessage(ChatColor.YELLOW + "  /ema reload" + ChatColor.GRAY + " - Reload evenmore.yml and modules");
        sender.sendMessage(ChatColor.YELLOW + "  /ema module <list|scan|enable|disable|reload|unload> [id]");
        return true;
    }

    private void sendStatus(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "=== InteractiveChat-EvenMoreAddon ===");
        sendModuleList(sender);
        String vaults = api.getVaultProviders().stream()
                .map(v -> v.getId() + (v.isAvailable() ? "(ON)" : "(OFF)"))
                .collect(Collectors.joining(", "));
        String crates = api.getCrateProviders().stream()
                .map(CrateProvider::getId)
                .map(id -> id + (api.getCrateProviders().stream().anyMatch(c -> c.getId().equals(id) && c.isAvailable()) ? "(ON)" : "(OFF)"))
                .collect(Collectors.joining(", "));
        sender.sendMessage(ChatColor.AQUA + "Vault providers: " + ChatColor.WHITE + (vaults.isEmpty() ? "none" : vaults));
        sender.sendMessage(ChatColor.AQUA + "Crate providers: " + ChatColor.WHITE + (crates.isEmpty() ? "none" : crates));
        sender.sendMessage(ChatColor.AQUA + "Placeholders: " + ChatColor.WHITE + api.getPlaceholderProviders().size()
                + ChatColor.GRAY + " | Snapshots: " + snapshotManager.size());
    }

    private void sendModuleList(CommandSender sender) {
        sender.sendMessage(ChatColor.AQUA + "Modules:");
        for (ModuleManager.ModuleRecord rec : moduleManager.getRecords()) {
            String state = rec.isEnabled() ? ChatColor.GREEN + "ENABLED" : ChatColor.RED + "DISABLED";
            String tag = rec.isExternal() ? ChatColor.GRAY + " [external]" : ChatColor.GRAY + " [built-in]";
            sender.sendMessage("  - " + ChatColor.WHITE + rec.getModule().getId() + " " + state + tag);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("interactivechat.evenmore.admin")) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return filter(Arrays.asList("status", "reload", "module"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("module")) {
            return filter(Arrays.asList("list", "scan", "enable", "disable", "reload", "unload"), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("module")) {
            List<String> ids = new ArrayList<>();
            for (ModuleManager.ModuleRecord r : moduleManager.getRecords()) {
                ids.add(r.getModule().getId());
            }
            return filter(ids, args[2]);
        }
        return Collections.emptyList();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix == null ? "" : prefix.toLowerCase();
        return options.stream().filter(s -> s.toLowerCase().startsWith(lower)).collect(Collectors.toList());
    }

}
