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
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateOpenListener;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateOpenRecord;
import dev.dinofeng.interactivechat.evenmore.api.module.AddonModule;
import github.scarsz.discordsrv.DiscordSRV;
import github.scarsz.discordsrv.api.ListenerPriority;
import github.scarsz.discordsrv.dependencies.jda.api.Permission;
import github.scarsz.discordsrv.dependencies.jda.api.entities.TextChannel;
import github.scarsz.discordsrv.dependencies.jda.api.requests.GatewayIntent;
import github.scarsz.discordsrv.util.DiscordUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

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
    private final CrateOpenListener crateOpenListener = this::sendCrateOpenNotification;
    private Object commandEvents;
    private boolean intentRequested = false;

    public DiscordSrvModule(InteractiveChatDiscordSrvAddon host) {
        this.host = host;
    }

    @Override
    public String getId() {
        return "discordsrv";
    }

    @Override
    public String getDisplayName() {
        return "DiscordSRV AddonPlus";
    }

    @Override
    public boolean isAvailable() {
        Plugin srv = Bukkit.getPluginManager().getPlugin("DiscordSRV");
        return srv != null && srv.isEnabled();
    }

    public void onLoadPhase() {
        if (!intentRequested) {
            DiscordSRV.api.requireIntent(GatewayIntent.GUILD_MESSAGE_REACTIONS);
            commandEvents = new DiscordCommandEvents();
            DiscordSRV.api.subscribe(commandEvents);
            intentRequested = true;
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

        DiscordReadyEvents readyEvents = new DiscordReadyEvents();
        LegacyDiscordCommandEvents legacyEvents = new LegacyDiscordCommandEvents();
        OutboundToDiscordEvents outboundEvents = new OutboundToDiscordEvents();
        InboundToGameEvents inboundEvents = new InboundToGameEvents();

        discordSrvSubscriptions.clear();
        if (commandEvents == null) {
            commandEvents = new DiscordCommandEvents();
        }
        discordSrvSubscriptions.add(commandEvents);
        discordSrvSubscriptions.add(readyEvents);
        discordSrvSubscriptions.add(legacyEvents);
        discordSrvSubscriptions.add(outboundEvents);
        discordSrvSubscriptions.add(inboundEvents);
        for (Object listener : discordSrvSubscriptions) {
            DiscordSRV.api.subscribe(listener);
        }

        Bukkit.getPluginManager().registerEvents(new InboundToGameEvents(), host);
        Bukkit.getPluginManager().registerEvents(new OutboundToDiscordEvents(), host);

        EvenMoreAddonAPI.get().registerCrateOpenListener(crateOpenListener);

        host.startDiscordServices(readyEvents);
    }

    private void sendCrateOpenNotification(CrateOpenRecord record) {
        if (record == null || !DiscordSRV.isReady || host.getEvenMoreBootstrap() == null) {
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

        Scheduler.runTaskAsynchronously(host, () -> {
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

                String chanceText = record.getChance() > 0 ? new DecimalFormat("0.##").format(record.getChance()) : "?";
                String title = DiscordTextSanitizer.sanitizeEmbedTitle(
                        titleTpl.replace("{Player}", record.getPlayerName())
                                .replace("{Crate}", record.getCrateName())
                                .replace("{Reward}", record.getRewardName()),
                        host.stripUnparsedMiniMessageTags
                );
                String desc = DiscordTextSanitizer.sanitizeDescription(
                        descTpl.replace("{Player}", record.getPlayerName())
                                .replace("{Crate}", record.getCrateName())
                                .replace("{Reward}", record.getRewardName())
                                .replace("{Chance}", chanceText)
                                .replace("{Provider}", record.getProviderId()),
                        host.stripUnparsedMiniMessageTags
                );
                String avatarUrl = "https://mc-heads.net/avatar/" + record.getPlayerUuid() + "/64";

                DiscordMessageContent content = new DiscordMessageContent(record.getPlayerName(), avatarUrl, embedColor);
                content.setTitle(title);
                content.addDescription(desc);
                content.setFooter("Crate: " + record.getCrateName() + " • " + record.getProviderId());

                if (showItemImage && record.getRewardItem() != null && host.isResourceManagerReady()) {
                    try {
                        BufferedImage icon = ImageGeneration.getItemStackImage(record.getRewardItem(), null, host.itemAltAir, 48);
                        if (icon != null) {
                            byte[] iconBytes = ImageUtils.toArray(icon);
                            content.addAttachment("Reward.png", iconBytes);
                            content.setThumbnail("attachment://Reward.png");
                        }
                        DiscordToolTip tip = DiscordItemStackUtils.getToolTip(record.getRewardItem(), null, host.showAdvanceDetails);
                        if (!tip.isHideTooltip() && (!tip.isBaseItem() || host.itemUseTooltipImageOnBaseItem)) {
                            AnimatedTooltipGifRenderer.RenderedAttachment rendered = AnimatedTooltipGifRenderer.renderItemTooltip(tip.getComponents(), record.getRewardItem(), null);
                            String fileName = "RewardTooltip." + rendered.getExtension();
                            content.addAttachment(fileName, rendered.getData());
                            content.addImageUrl("attachment://" + fileName);
                        }
                    } catch (Throwable ignored) {
                    }
                }

                content.toJDAMessageRestAction(channel).queue();
            } catch (Throwable ignored) {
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

    public static boolean isDiscordSrvReady() {
        return DiscordSRV.isReady;
    }

    public static void triggerReady(Object readyEvents) {
        if (readyEvents instanceof DiscordReadyEvents) {
            ((DiscordReadyEvents) readyEvents).ready();
        }
    }

    @Override
    public void onReload() {
        host.reloadConfig();
        host.reloadTextures(false, false);
    }

    @Override
    public void onDisable() {
        EvenMoreAddonAPI.get().unregisterCrateOpenListener(crateOpenListener);
        for (Object listener : discordSrvSubscriptions) {
            try {
                DiscordSRV.api.unsubscribe(listener);
            } catch (Throwable ignored) {
            }
        }
        discordSrvSubscriptions.clear();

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
