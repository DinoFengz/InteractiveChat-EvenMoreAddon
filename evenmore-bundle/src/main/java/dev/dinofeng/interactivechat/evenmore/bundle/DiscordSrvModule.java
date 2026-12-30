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
package dev.dinofeng.interactivechat.evenmore.bundle;

import com.loohp.interactivechat.libs.com.loohp.platformscheduler.Scheduler;
import com.loohp.interactivechatdiscordsrvaddon.InteractiveChatDiscordSrvAddon;
import com.loohp.interactivechatdiscordsrvaddon.graphics.ImageGeneration;
import com.loohp.interactivechatdiscordsrvaddon.graphics.ImageUtils;
import com.loohp.interactivechatdiscordsrvaddon.listeners.DiscordCommandEvents;
import com.loohp.interactivechatdiscordsrvaddon.listeners.DiscordInteractionEvents;
import com.loohp.interactivechatdiscordsrvaddon.listeners.DiscordReadyEvents;
import com.loohp.interactivechatdiscordsrvaddon.listeners.InboundToGameEvents;
import com.loohp.interactivechatdiscordsrvaddon.listeners.LegacyDiscordCommandEvents;
import com.loohp.interactivechatdiscordsrvaddon.listeners.OutboundToDiscordEvents;
import com.loohp.interactivechatdiscordsrvaddon.objectholders.DiscordMessageContent;
import com.loohp.interactivechatdiscordsrvaddon.utils.DiscordItemStackUtils.DiscordToolTip;
import com.loohp.interactivechatdiscordsrvaddon.utils.AnimatedTooltipGifRenderer;
import com.loohp.interactivechatdiscordsrvaddon.utils.DiscordItemStackUtils;
import com.loohp.interactivechatdiscordsrvaddon.utils.DiscordTextSanitizer;
import dev.dinofeng.interactivechat.evenmore.api.EvenMoreAddonAPI;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateOpenRecord;
import dev.dinofeng.interactivechat.evenmore.api.module.AddonModule;
import dev.dinofeng.interactivechat.evenmore.core.crate.CrateOpenBatcher;
import github.scarsz.discordsrv.DiscordSRV;
import github.scarsz.discordsrv.api.ListenerPriority;
import github.scarsz.discordsrv.api.commands.SlashCommandProvider;
import github.scarsz.discordsrv.dependencies.jda.api.Permission;
import github.scarsz.discordsrv.dependencies.jda.api.entities.TextChannel;
import github.scarsz.discordsrv.dependencies.jda.api.requests.GatewayIntent;
import github.scarsz.discordsrv.util.DiscordUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredListener;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.text.DecimalFormat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Isolated DiscordSRV integration runtime.
 * This class is ONLY loaded when DiscordSRV is actually installed and enabled,
 * so InteractiveChat-EvenMoreAddon boots cleanly without DiscordSRV.
 */
public final class DiscordSrvModule implements AddonModule {

    private final InteractiveChatDiscordSrvAddon host;
    private final List<Object> discordSrvSubscriptions = new ArrayList<>();
    private final CrateOpenBatcher crateOpenBatcher;
    private Object commandEvents;
    private boolean intentRequested = false;

    public DiscordSrvModule(InteractiveChatDiscordSrvAddon host) {
        this.host = host;
        this.crateOpenBatcher = new CrateOpenBatcher(flush -> Scheduler.runTaskLaterAsynchronously(host, flush, 100L), this::sendCrateOpenNotification);
    }

    @Override
    public String getId() {
        return "discordsrv";
    }

    @Override
    public String getDisplayName() {
        return "DiscordSRV Integration";
    }

    @Override
    public boolean isAvailable() {
        Plugin srv = Bukkit.getPluginManager().getPlugin("DiscordSRV");
        return srv != null && srv.isEnabled();
    }

    public void onLoadPhase() {
        if (!intentRequested) {
            if (!DiscordSRV.isReady) {
                try {
                    DiscordSRV.api.requireIntent(GatewayIntent.GUILD_MESSAGE_REACTIONS);
                } catch (IllegalStateException ignored) {
                    // Hot-loaded after JDA already initialized
                }
            }
            commandEvents = new DiscordCommandEvents();
            subscribe(commandEvents);
            intentRequested = true;
        }
    }

    private void subscribe(Object listener) {
        // DiscordSRV does not check for duplicates: a listener added again gets every event twice
        if (!discordSrvSubscriptions.contains(listener)) {
            DiscordSRV.api.subscribe(listener);
            discordSrvSubscriptions.add(listener);
        }
    }

    /** Also needed if the module was never enabled, because {@link #onLoadPhase()} already subscribes. */
    public void unsubscribeAll() {
        for (Object listener : discordSrvSubscriptions) {
            try {
                DiscordSRV.api.unsubscribe(listener);
            } catch (Throwable ignored) {
            }
        }
        discordSrvSubscriptions.clear();
    }

    /** Removes the Bukkit listeners of the DiscordSRV part; the host itself and the other modules keep theirs. */
    static void unregisterDiscordListeners(Plugin host) {
        for (RegisteredListener registered : HandlerList.getRegisteredListeners(host)) {
            Listener listener = registered.getListener();
            if (listener == host || !listener.getClass().getName().startsWith("com.loohp.interactivechatdiscordsrvaddon.")) {
                continue;
            }
            HandlerList.unregisterAll(listener);
            if (listener instanceof SlashCommandProvider) {
                DiscordSRV.api.removeSlashCommandProvider((SlashCommandProvider) listener);
            }
        }
    }

    public static List<Permission> getRequiredPermissions() {
        return Collections.unmodifiableList(Arrays.asList(
                Permission.MESSAGE_READ,
                Permission.MESSAGE_WRITE,
                Permission.MESSAGE_MANAGE,
                Permission.MESSAGE_EMBED_LINKS,
                Permission.MESSAGE_ATTACH_FILES,
                Permission.MANAGE_WEBHOOKS
        ));
    }

    public static Object parseListenerPriority(String value) {
        return ListenerPriority.valueOf(value.toUpperCase());
    }

    public static void reloadDiscordSrvRegexes() {
        if (InteractiveChatDiscordSrvAddon.discordsrv != null) {
            InteractiveChatDiscordSrvAddon.discordsrv.reloadRegexes();
        }
    }

    @Override
    public void onEnable(Plugin owner) {
        InteractiveChatDiscordSrvAddon.discordsrv = DiscordSRV.getPlugin();
        host.initializeDiscordRuntime();

        if (commandEvents == null) {
            commandEvents = new DiscordCommandEvents();
        }
        subscribe(commandEvents);
        // Its constructor already does the ready work if DiscordSRV is ready (hot-loading)
        subscribe(new DiscordReadyEvents());
        subscribe(new LegacyDiscordCommandEvents());
        subscribe(new OutboundToDiscordEvents());
        subscribe(new InboundToGameEvents());

        Bukkit.getPluginManager().registerEvents(new InboundToGameEvents(), host);
        Bukkit.getPluginManager().registerEvents(new OutboundToDiscordEvents(), host);

        EvenMoreAddonAPI.get().registerCrateOpenListener(crateOpenBatcher);

        host.startDiscordServices();
    }

    /** Sends one message for a player's openings of one crate. */
    private void sendCrateOpenNotification(List<CrateOpenRecord> batch) {
        if (!DiscordSRV.isReady || host.getEvenMoreBootstrap() == null) {
            return;
        }
        YamlConfiguration cfg = host.getEvenMoreBootstrap().getConfig();
        if (cfg == null || !cfg.getBoolean("Modules.Crates.DiscordNotify.Enabled", true)) {
            return;
        }
        String channelKey = cfg.getString("Modules.Crates.DiscordNotify.Channel", "global");
        boolean showItemImage = cfg.getBoolean("Modules.Crates.DiscordNotify.ShowRewardImage", true);
        String colorHex = cfg.getString("Modules.Crates.DiscordNotify.EmbedColor", "#FF69B4");
        String titleTpl = cfg.getString("Modules.Crates.DiscordNotify.Title", "{Player} opened {Crate}!");
        String descTpl = cfg.getString("Modules.Crates.DiscordNotify.Description", "Won **{Reward}** ({Chance}%)");

        AnimatedTooltipGifRenderer.getGifExecutor().execute(() -> {
            try {
                TextChannel channel = resolveCrateChannel(channelKey);
                if (channel == null) {
                    return;
                }
                Color embedColor;
                try {
                    embedColor = Color.decode(colorHex.startsWith("#") ? colorHex : ("#" + colorHex));
                } catch (Exception e) {
                    embedColor = new Color(255, 105, 180);
                }

                CrateOpenRecord record = batch.get(0);
                boolean single = batch.size() == 1;
                String cleanCrate = DiscordTextSanitizer.stripUnparsedMiniMessageTags(record.getCrateName());
                String cleanReward = DiscordTextSanitizer.stripUnparsedMiniMessageTags(record.getRewardName());
                String title = DiscordTextSanitizer.sanitizeEmbedTitle(
                        titleTpl.replace("{Player}", record.getPlayerName())
                                .replace("{Crate}", cleanCrate)
                                .replace("{Reward}", single ? cleanReward : batch.size() + " rewards"),
                        true
                );
                String desc = DiscordTextSanitizer.sanitizeDescription(
                        CrateOpenBatcher.describe(batch, each -> descTpl.replace("{Player}", each.getPlayerName())
                                .replace("{Crate}", DiscordTextSanitizer.stripUnparsedMiniMessageTags(each.getCrateName()))
                                .replace("{Reward}", DiscordTextSanitizer.stripUnparsedMiniMessageTags(each.getRewardName()))
                                .replace("{Chance}", each.getChance() > 0 ? new DecimalFormat("0.##").format(each.getChance()) : "?")
                                .replace("{Provider}", each.getProviderId())),
                        true
                );
                String footer = DiscordTextSanitizer.sanitizeFooter("Crate: " + cleanCrate + " • " + record.getProviderId(), true);
                String avatarUrl = "https://mc-heads.net/avatar/" + record.getPlayerUuid() + "/64";

                DiscordMessageContent content = new DiscordMessageContent(record.getPlayerName(), avatarUrl, embedColor);
                content.setTitle(title);
                content.addDescription(desc);
                content.setFooter(footer);

                // Pick best reward item to showcase (single reward, or rarest reward with an item in a batch)
                CrateOpenRecord showcase = null;
                if (showItemImage && host.isResourceManagerReady()) {
                    for (CrateOpenRecord each : batch) {
                        if (each.getRewardItem() == null) {
                            continue;
                        }
                        if (showcase == null) {
                            showcase = each;
                        } else if (each.getChance() > 0 && (showcase.getChance() <= 0 || each.getChance() < showcase.getChance())) {
                            showcase = each;
                        }
                    }
                }
                if (showcase != null && showcase.getRewardItem() != null) {
                    try {
                        BufferedImage icon = ImageGeneration.getItemStackImage(showcase.getRewardItem(), null, host.itemAltAir, 48);
                        if (icon != null) {
                            byte[] iconBytes = ImageUtils.toArray(icon);
                            content.addAttachment("Reward.png", iconBytes);
                            content.setThumbnail("attachment://Reward.png");
                        }
                        DiscordToolTip tip = DiscordItemStackUtils.getToolTip(showcase.getRewardItem(), null, host.showAdvanceDetails);
                        if (!tip.isHideTooltip() && (!tip.isBaseItem() || host.itemUseTooltipImageOnBaseItem)) {
                            AnimatedTooltipGifRenderer.RenderedAttachment rendered = AnimatedTooltipGifRenderer.renderItemTooltip(tip.getComponents(), showcase.getRewardItem(), null);
                            String fileName = "RewardTooltip." + rendered.getExtension();
                            content.addAttachment(fileName, rendered.getData());
                            content.addImageUrl("attachment://" + fileName);
                        }
                    } catch (Throwable imgErr) {
                        host.getLogger().warning("[EvenMoreAddon] Could not render crate reward image for '" + showcase.getRewardName() + "': " + imgErr.getMessage());
                    }
                }

                content.toJDAMessageRestAction(channel).queue();
            } catch (Throwable t) {
                host.getLogger().warning("[EvenMoreAddon] Failed to send crate-open Discord notification: " + t.getMessage());
            }
        });
    }

    private static TextChannel resolveCrateChannel(String channelKey) {
        if (channelKey != null && !channelKey.trim().isEmpty()) {
            String trimmed = channelKey.trim();
            if (trimmed.matches("\\d{15,}")) {
                TextChannel byId = DiscordUtil.getJda() != null ? DiscordUtil.getJda().getTextChannelById(trimmed) : null;
                if (byId != null) {
                    return byId;
                }
            }
            TextChannel mapped = DiscordSRV.getPlugin().getDestinationTextChannelForGameChannelName(trimmed);
            if (mapped != null) {
                return mapped;
            }
        }
        return DiscordSRV.getPlugin().getMainTextChannel();
    }

    @Override
    public void onReload() {
        host.reloadConfig();
        host.reloadTextures(false, false);
    }

    @Override
    public void onDisable() {
        EvenMoreAddonAPI.get().unregisterCrateOpenListener(crateOpenBatcher);
        crateOpenBatcher.clear();
        unsubscribeAll();
        unregisterDiscordListeners(host);

        try {
            if (DiscordUtil.getJda() != null) {
                List<Object> registered = new ArrayList<>(DiscordUtil.getJda().getRegisteredListeners());
                for (Object listener : registered) {
                    if (listener != null && listener.getClass().getName().startsWith("com.loohp.interactivechatdiscordsrvaddon.")) {
                        DiscordUtil.getJda().removeEventListener(listener);
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            DiscordInteractionEvents.unregisterAll();
        } catch (Throwable ignored) {
        }
        try {
            OutboundToDiscordEvents.DATA.clear();
            OutboundToDiscordEvents.RESEND_WITH_ATTACHMENT.clear();
        } catch (Throwable ignored) {
        }

        host.shutdownDiscordServices();
        InteractiveChatDiscordSrvAddon.discordsrv = null;
    }

}
