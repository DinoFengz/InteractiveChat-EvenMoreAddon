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
package dev.dinofeng.interactivechat.evenmore.core.crate;

import dev.dinofeng.interactivechat.evenmore.api.EvenMoreAddonAPI;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateInfo;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateProvider;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateRewardInfo;
import dev.dinofeng.interactivechat.evenmore.api.module.AddonModule;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.ChatPlaceholderContext;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.ChatPlaceholderProvider;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.PlaceholderResult;
import dev.dinofeng.interactivechat.evenmore.core.snapshot.ReadOnlySnapshotManager;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.awt.Color;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Built-in hot-pluggable Crates module supporting ExcellentCrates, CrazyCrates,
 * CrateReloaded, and any custom {@link CrateProvider} registered via {@link EvenMoreAddonAPI}.
 *
 * Placeholders:
 * - [crate:<id>]    -> previews crate rewards in a read-only GUI & Discord embed
 * - [cratekey:<id>] -> shows sender's virtual key count for that crate
 * - [keys]          -> summarizes sender's virtual keys across all detected crate plugins
 */
public final class CrateModule implements AddonModule {

    private static final DecimalFormat CHANCE_FORMAT = new DecimalFormat("0.##");

    private final EvenMoreAddonAPI api;
    private final Supplier<YamlConfiguration> configSupplier;

    private final CrateProvider excellentCrates = new ExcellentCratesProvider();
    private final CrateProvider crazyCrates = new CrazyCratesProvider();
    private final CrateProvider crateReloaded = new CrateReloadedProvider();
    private final CrateOpenEventBridge openEventBridge;

    private Pattern cratePattern = Pattern.compile("(?i)\\[crate:([a-zA-Z0-9_-]+)\\]");
    private Pattern crateKeyPattern = Pattern.compile("(?i)\\[cratekey:([a-zA-Z0-9_-]+)\\]");
    private Pattern keysPattern = Pattern.compile("(?i)\\[keys\\]");
    private String crateReplaceText = "&f[&d{Crate} Crate&f]";
    private String crateKeyReplaceText = "&f[&e{Player}: {Amount}x {Crate} Key&f]";
    private String keysReplaceText = "&f[&e{Player}'s Keys: {Total}&f]";
    private boolean requirePermission = true;
    private Color embedColor = new Color(255, 105, 180);

    public CrateModule(EvenMoreAddonAPI api, Supplier<YamlConfiguration> configSupplier) {
        this.api = api;
        this.configSupplier = configSupplier;
        this.openEventBridge = new CrateOpenEventBridge(api);
    }

    @Override
    public String getId() {
        return "crates";
    }

    @Override
    public String getDisplayName() {
        return "Crates Integration (ExcellentCrates / CrazyCrates / CrateReloaded)";
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public void onEnable(Plugin owner) {
        onReload();
        api.registerCrateProvider(excellentCrates);
        api.registerCrateProvider(crazyCrates);
        api.registerCrateProvider(crateReloaded);

        api.registerPlaceholder(new CratePlaceholder());
        api.registerPlaceholder(new CrateKeyPlaceholder());
        api.registerPlaceholder(new AllKeysPlaceholder());

        int hookedEvents = openEventBridge.registerAll(owner);
        if (hookedEvents > 0) {
            owner.getLogger().info("[EvenMoreAddon] Hooked " + hookedEvents + " crate-open event listener(s) for Discord notifications.");
        }
    }

    @Override
    public void onReload() {
        YamlConfiguration cfg = configSupplier.get();
        if (cfg == null) {
            return;
        }
        cratePattern = Pattern.compile(cfg.getString("Modules.Crates.CrateRegex", "(?i)\\[crate:([a-zA-Z0-9_-]+)\\]"));
        crateKeyPattern = Pattern.compile(cfg.getString("Modules.Crates.CrateKeyRegex", "(?i)\\[cratekey:([a-zA-Z0-9_-]+)\\]"));
        keysPattern = Pattern.compile(cfg.getString("Modules.Crates.AllKeysRegex", "(?i)\\[keys\\]"));
        crateReplaceText = cfg.getString("Modules.Crates.CrateReplaceText", "&f[&d{Crate} Crate&f]");
        crateKeyReplaceText = cfg.getString("Modules.Crates.CrateKeyReplaceText", "&f[&e{Player}: {Amount}x {Crate} Key&f]");
        keysReplaceText = cfg.getString("Modules.Crates.AllKeysReplaceText", "&f[&e{Player}'s Keys: {Total}&f]");
        requirePermission = cfg.getBoolean("Modules.Crates.RequirePermission", true);
        embedColor = parseHex(cfg.getString("Modules.Crates.EmbedColor", "#FF69B4"), new Color(255, 105, 180));
    }

    @Override
    public void onDisable() {
        openEventBridge.unregisterAll();
        api.unregisterPlaceholder("crates:crate");
        api.unregisterPlaceholder("crates:key");
        api.unregisterPlaceholder("crates:keys");
        api.unregisterCrateProvider(excellentCrates.getId());
        api.unregisterCrateProvider(crazyCrates.getId());
        api.unregisterCrateProvider(crateReloaded.getId());
    }

    private Optional<CrateInfo> findCrate(String crateId) {
        for (CrateProvider provider : api.getAvailableCrateProviders()) {
            Optional<CrateInfo> info = provider.getCrate(crateId);
            if (info.isPresent()) {
                return info;
            }
        }
        return Optional.empty();
    }

    private Inventory buildCratePreviewInventory(CrateInfo crate) {
        int rewardCount = crate.getRewards().size();
        int size = ReadOnlySnapshotManager.normalizeSize(Math.max(9, rewardCount));
        String title = color("&d" + crate.getDisplayName() + " Rewards");
        Inventory inv = ReadOnlySnapshotManager.createReadOnlyInventory(size, title, "crate:" + crate.getId());
        for (int i = 0; i < Math.min(rewardCount, size); i++) {
            CrateRewardInfo reward = crate.getRewards().get(i);
            ItemStack item = reward.getPreviewItem() == null ? new ItemStack(Material.PAPER) : reward.getPreviewItem().clone();
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                if (reward.getDisplayName() != null && !reward.getDisplayName().isEmpty() && !meta.hasDisplayName()) {
                    meta.setDisplayName(color("&f" + reward.getDisplayName()));
                }
                List<String> lore = meta.hasLore() && meta.getLore() != null ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
                if (reward.getChance() > 0) {
                    lore.add(color("&7Chance: &e" + CHANCE_FORMAT.format(reward.getChance()) + "%"));
                }
                meta.setLore(lore);
                item.setItemMeta(meta);
            }
            inv.setItem(i, item);
        }
        return inv;
    }

    private final class CratePlaceholder implements ChatPlaceholderProvider {
        @Override
        public String getId() {
            return "crates:crate";
        }

        @Override
        public Pattern getPattern() {
            return cratePattern;
        }

        @Override
        public int getPriority() {
            return 15;
        }

        @Override
        public String getPermission() {
            return requirePermission ? "interactivechat.module.crate" : null;
        }

        @Override
        public Optional<PlaceholderResult> resolve(ChatPlaceholderContext context) {
            String crateId = context.group(1);
            Optional<CrateInfo> opt = findCrate(crateId);
            if (!opt.isPresent()) {
                return Optional.empty();
            }
            CrateInfo crate = opt.get();
            String display = color(crateReplaceText
                    .replace("{Crate}", crate.getDisplayName())
                    .replace("{Id}", crate.getId())
                    .replace("{Provider}", crate.getProviderId()));
            List<String> hover = Arrays.asList(
                    color("&d" + crate.getDisplayName() + " &7(" + crate.getRewards().size() + " rewards)"),
                    color("&eClick to preview rewards!")
            );
            Inventory preview = buildCratePreviewInventory(crate);
            return Optional.of(PlaceholderResult.builder(display)
                    .hoverLines(hover)
                    .previewInventory(preview, ChatColor.stripColor(crate.getDisplayName()) + " Rewards")
                    .discordEmbedColor(embedColor)
                    .discordDescription(crate.getRewards().size() + " rewards (" + crate.getProviderId() + ")")
                    .build());
        }
    }

    private final class CrateKeyPlaceholder implements ChatPlaceholderProvider {
        @Override
        public String getId() {
            return "crates:key";
        }

        @Override
        public Pattern getPattern() {
            return crateKeyPattern;
        }

        @Override
        public int getPriority() {
            return 15;
        }

        @Override
        public String getPermission() {
            return requirePermission ? "interactivechat.module.crate" : null;
        }

        @Override
        public Optional<PlaceholderResult> resolve(ChatPlaceholderContext context) {
            String crateId = context.group(1);
            for (CrateProvider provider : api.getAvailableCrateProviders()) {
                Optional<CrateInfo> opt = provider.getCrate(crateId);
                if (!opt.isPresent()) {
                    continue;
                }
                int count = provider.getVirtualKeyCount(context.getSenderUuid(), crateId);
                CrateInfo crate = opt.get();
                String display = color(crateKeyReplaceText
                        .replace("{Player}", context.getSenderName())
                        .replace("{Crate}", crate.getDisplayName())
                        .replace("{Amount}", String.valueOf(count)));
                List<String> hover = Arrays.asList(
                        color("&e" + context.getSenderName() + " has &6" + count + "x &e" + crate.getDisplayName() + " key(s)."),
                        color("&7Source: " + provider.getId())
                );
                return Optional.of(PlaceholderResult.builder(display)
                        .hoverLines(hover)
                        .discordEmbedColor(embedColor)
                        .discordDescription(context.getSenderName() + " has " + count + "x " + ChatColor.stripColor(crate.getDisplayName()) + " key(s)")
                        .build());
            }
            return Optional.empty();
        }
    }

    private final class AllKeysPlaceholder implements ChatPlaceholderProvider {
        @Override
        public String getId() {
            return "crates:keys";
        }

        @Override
        public Pattern getPattern() {
            return keysPattern;
        }

        @Override
        public int getPriority() {
            return 14;
        }

        @Override
        public String getPermission() {
            return requirePermission ? "interactivechat.module.crate" : null;
        }

        @Override
        public Optional<PlaceholderResult> resolve(ChatPlaceholderContext context) {
            Map<String, Integer> all = new LinkedHashMap<>();
            int total = 0;
            for (CrateProvider provider : api.getAvailableCrateProviders()) {
                Map<String, Integer> keys = provider.getAllVirtualKeys(context.getSenderUuid());
                for (Map.Entry<String, Integer> e : keys.entrySet()) {
                    all.merge(e.getKey(), e.getValue(), Integer::sum);
                    total += e.getValue();
                }
            }
            if (total == 0 && api.getAvailableCrateProviders().isEmpty()) {
                return Optional.empty();
            }
            String display = color(keysReplaceText
                    .replace("{Player}", context.getSenderName())
                    .replace("{Total}", String.valueOf(total)));
            List<String> hover = new ArrayList<>();
            hover.add(color("&6" + context.getSenderName() + "'s Virtual Crate Keys:"));
            if (all.isEmpty()) {
                hover.add(color("&7No virtual keys."));
            } else {
                for (Map.Entry<String, Integer> e : all.entrySet()) {
                    hover.add(color("&e- " + e.getKey() + ": &f" + e.getValue()));
                }
            }
            return Optional.of(PlaceholderResult.builder(display)
                    .hoverLines(hover)
                    .discordEmbedColor(embedColor)
                    .build());
        }
    }

    private static String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s == null ? "" : s);
    }

    private static Color parseHex(String hex, Color fallback) {
        if (hex == null) {
            return fallback;
        }
        try {
            return Color.decode(hex.startsWith("#") ? hex : ("#" + hex));
        } catch (Exception e) {
            return fallback;
        }
    }

}
