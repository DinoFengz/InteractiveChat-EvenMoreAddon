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

import dev.dinofeng.interactivechat.evenmore.api.EvenMoreAddonAPI;
import dev.dinofeng.interactivechat.evenmore.api.module.AddonModule;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.ChatPlaceholderContext;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.ChatPlaceholderProvider;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.PlaceholderResult;
import dev.dinofeng.interactivechat.evenmore.api.vault.VaultProvider;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.Plugin;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Built-in hot-pluggable module for sharing virtual vaults via [vault1], [vault2], [pv1], etc.
 */
public final class VaultModule implements AddonModule, ChatPlaceholderProvider {

    private final EvenMoreAddonAPI api;
    private final Supplier<YamlConfiguration> configSupplier;
    private final PlayerVaultXProvider builtInProvider = new PlayerVaultXProvider();

    private Pattern pattern = Pattern.compile("(?i)\\[(?:vault|pv)(\\d+)\\]");
    private int maxVaultNumber = 100;
    private boolean checkVaultPermission = true;
    private boolean requireChatPermission = true;
    private String replaceText = "&f[&6{Player}'s Vault #{Vault}&f]";
    private String invTitle = "&6{Player}'s Vault #{Vault}";
    private List<String> hoverLines = Arrays.asList("&eClick to preview &6{Player}'s Vault #{Vault}&e!");
    private Color embedColor = new Color(255, 215, 0);

    public VaultModule(EvenMoreAddonAPI api, Supplier<YamlConfiguration> configSupplier) {
        this.api = api;
        this.configSupplier = configSupplier;
    }

    @Override
    public String getId() {
        return "playervaultx";
    }

    @Override
    public String getDisplayName() {
        return "PlayerVaultsX Integration";
    }

    @Override
    public boolean isAvailable() {
        return true; // Allows third-party VaultProviders even if PlayerVaultsX isn't installed yet
    }

    @Override
    public void onEnable(Plugin owner) {
        onReload();
        api.registerVaultProvider(builtInProvider);
        api.registerPlaceholder(this);
    }

    @Override
    public void onReload() {
        YamlConfiguration cfg = configSupplier.get();
        if (cfg == null) {
            return;
        }
        pattern = Pattern.compile(cfg.getString("Modules.PlayerVaultX.KeywordRegex", "(?i)\\[(?:vault|pv)(\\d+)\\]"));
        maxVaultNumber = cfg.getInt("Modules.PlayerVaultX.MaxVaultNumber", 100);
        checkVaultPermission = cfg.getBoolean("Modules.PlayerVaultX.CheckVaultPermission", true);
        requireChatPermission = cfg.getBoolean("Modules.PlayerVaultX.RequirePermission", true);
        replaceText = cfg.getString("Modules.PlayerVaultX.ReplaceText", "&f[&6{Player}'s Vault #{Vault}&f]");
        invTitle = cfg.getString("Modules.PlayerVaultX.InventoryTitle", "&6{Player}'s Vault #{Vault}");
        List<String> lines = cfg.getStringList("Modules.PlayerVaultX.HoverText");
        if (lines != null && !lines.isEmpty()) {
            hoverLines = lines;
        }
        embedColor = parseHex(cfg.getString("Modules.PlayerVaultX.EmbedColor", "#FFD700"), new Color(255, 215, 0));
    }

    @Override
    public void onDisable() {
        api.unregisterPlaceholder(getId());
        api.unregisterVaultProvider(builtInProvider.getId());
    }

    @Override
    public Pattern getPattern() {
        return pattern;
    }

    @Override
    public int getPriority() {
        return 20;
    }

    @Override
    public String getPermission() {
        return requireChatPermission ? "interactivechat.module.vault" : null;
    }

    @Override
    public Optional<PlaceholderResult> resolve(ChatPlaceholderContext context) {
        int vaultNum;
        try {
            vaultNum = Integer.parseInt(context.group(1));
        } catch (Exception e) {
            return Optional.empty();
        }
        if (vaultNum < 1 || vaultNum > maxVaultNumber) {
            return Optional.empty();
        }
        Optional<VaultProvider> optProvider = api.getFirstAvailableVaultProvider();
        if (!optProvider.isPresent()) {
            return Optional.empty();
        }
        VaultProvider provider = optProvider.get();
        if (checkVaultPermission && (context.getOnlineSender() == null || !provider.hasAccess(context.getOnlineSender(), vaultNum))) {
            return Optional.empty();
        }
        String formattedTitle = color(format(invTitle, context.getSenderName(), vaultNum));
        Inventory snapshot = provider.loadSnapshot(context.getSenderUuid(), vaultNum, formattedTitle);
        if (snapshot == null) {
            return Optional.empty();
        }

        List<String> renderedHover = new ArrayList<>(hoverLines.size());
        for (String line : hoverLines) {
            renderedHover.add(color(format(line, context.getSenderName(), vaultNum)));
        }

        return Optional.of(PlaceholderResult.builder(color(format(replaceText, context.getSenderName(), vaultNum)))
                .hoverLines(renderedHover)
                .previewInventory(snapshot, ChatColor.stripColor(formattedTitle))
                .discordEmbedColor(embedColor)
                .build());
    }

    private String format(String template, String playerName, int vaultNum) {
        return (template == null ? "" : template)
                .replace("{Player}", playerName == null ? "Player" : playerName)
                .replace("{Vault}", String.valueOf(vaultNum));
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
