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
package dev.dinofeng.interactivechat.evenmore.core.bridge;

import com.loohp.interactivechat.InteractiveChat;
import com.loohp.interactivechat.api.events.PostPacketComponentProcessEvent;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.Component;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.TextReplacementConfig;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.event.ClickEvent;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.event.HoverEvent;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import com.loohp.interactivechat.registry.Registry;
import dev.dinofeng.interactivechat.evenmore.api.EvenMoreAddonAPI;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.ChatPlaceholderContext;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.ChatPlaceholderProvider;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.PlaceholderResult;
import dev.dinofeng.interactivechat.evenmore.core.snapshot.ReadOnlySnapshotManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dynamic InteractiveChat packet listener that routes ALL registered
 * {@link ChatPlaceholderProvider}s from {@link EvenMoreAddonAPI}.
 * Because providers are queried live, modules can be hot-plugged/unplugged without restarting.
 */
public final class EvenMoreChatBridge implements Listener {

    // shortcut: fixed limit of different placeholders per message, make it an evenmore.yml setting if servers need another value
    public static final int MAX_PLACEHOLDERS_PER_MESSAGE = 5;

    public static final class ResolvedPlaceholder {
        private final PlaceholderResult result;
        private final String snapshotId;
        private final long createdAt = System.currentTimeMillis();

        private ResolvedPlaceholder(PlaceholderResult result, String snapshotId) {
            this.result = result;
            this.snapshotId = snapshotId;
        }

        /** Null if the provider left the text untouched. */
        public PlaceholderResult getResult() {
            return result;
        }
    }

    private final EvenMoreAddonAPI api;
    private final ReadOnlySnapshotManager snapshotManager;
    private final LongSupplier snapshotTtlSupplier;
    private final Map<String, ResolvedPlaceholder> recentResults = new ConcurrentHashMap<>();

    public EvenMoreChatBridge(EvenMoreAddonAPI api, ReadOnlySnapshotManager snapshotManager, LongSupplier snapshotTtlSupplier) {
        this.api = api;
        this.snapshotManager = snapshotManager;
        this.snapshotTtlSupplier = snapshotTtlSupplier;
    }

    /**
     * InteractiveChat only marks the sender of messages that contain its own placeholders, so mark ours the same way.
     * Must run after InteractiveChat's chat listener, which removes marks typed by players.
     */
    public void onChat(AsyncPlayerChatEvent event) {
        String message = event.getMessage();
        if (InteractiveChat.useAccurateSenderFinder && !Registry.ID_PATTERN.matcher(message).find()
                && api.getPlaceholderProviders().stream().map(ChatPlaceholderProvider::getPattern).anyMatch(p -> p != null && p.matcher(message).find())) {
            event.setMessage(message + " <chat=" + event.getPlayer().getUniqueId() + ">");
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPostPacketComponentProcess(PostPacketComponentProcessEvent event) {
        List<ChatPlaceholderProvider> providers = api.getPlaceholderProviders();
        if (providers.isEmpty()) {
            return;
        }
        UUID senderUuid = event.getSender();
        if (senderUuid == null) {
            return;
        }
        Component component = event.getComponent();
        if (component == null) {
            return;
        }

        String plain = PlainTextComponentSerializer.plainText().serialize(component);
        if (plain == null || plain.isEmpty()) {
            return;
        }

        Player onlineSender = Bukkit.getPlayer(senderUuid);
        String senderName = onlineSender != null ? onlineSender.getName() : Bukkit.getOfflinePlayer(senderUuid).getName();
        if (senderName == null) {
            senderName = "Player";
        }

        int remaining = MAX_PLACEHOLDERS_PER_MESSAGE;
        boolean changed = false;
        for (ChatPlaceholderProvider provider : providers) {
            Map<String, ResolvedPlaceholder> resolved = resolve(provider, plain, senderUuid, senderName, onlineSender, false, remaining);
            if (resolved.isEmpty()) {
                continue;
            }
            remaining -= resolved.size();

            TextReplacementConfig config = TextReplacementConfig.builder()
                    .match(provider.getPattern())
                    .replacement((matchResult, builder) -> {
                        ResolvedPlaceholder found = resolved.get(matchResult.group(0));
                        if (found == null || found.result == null) {
                            return builder;
                        }
                        PlaceholderResult res = found.result;
                        Component display = LegacyComponentSerializer.legacySection().deserialize(res.getDisplayText());

                        if (!res.getHoverLines().isEmpty()) {
                            Component hover = Component.empty();
                            for (int i = 0; i < res.getHoverLines().size(); i++) {
                                if (i > 0) {
                                    hover = hover.append(Component.newline());
                                }
                                hover = hover.append(LegacyComponentSerializer.legacySection().deserialize(res.getHoverLines().get(i)));
                            }
                            display = display.hoverEvent(HoverEvent.showText(hover));
                        }

                        if (found.snapshotId != null) {
                            display = display.clickEvent(ClickEvent.runCommand("/ema view " + found.snapshotId));
                        }
                        return display;
                    })
                    .build();

            Component updated = component.replaceText(config);
            if (updated != component) {
                component = updated;
                plain = PlainTextComponentSerializer.plainText().serialize(component);
                changed = true;
            }
        }

        if (changed) {
            event.setComponent(component);
        }
    }

    /**
     * Resolves the provider's placeholders in a message, keyed by their text, at most {@code limit} different ones.
     * Each is resolved once per 1.5 seconds, however often it is repeated and however many players receive it.
     * Permissions can only be checked for a sender on this server, so for anyone else a required one counts as missing.
     */
    public Map<String, ResolvedPlaceholder> resolve(ChatPlaceholderProvider provider, String plain, UUID senderUuid, String senderName, Player onlineSender, boolean forDiscord, int limit) {
        Pattern pattern = provider.getPattern();
        String perm = provider.getPermission();
        if (pattern == null || (perm != null && !perm.isEmpty() && (onlineSender == null || !onlineSender.hasPermission(perm)))) {
            return Collections.emptyMap();
        }
        long now = System.currentTimeMillis();
        recentResults.values().removeIf(e -> now - e.createdAt > 1500L);

        Map<String, ResolvedPlaceholder> resolved = new LinkedHashMap<>();
        Matcher matcher = pattern.matcher(plain);
        while (resolved.size() < limit && matcher.find()) {
            String text = matcher.group();
            String cacheKey = senderUuid + ":" + provider.getId() + ":" + forDiscord + ":" + text;
            resolved.put(text, recentResults.computeIfAbsent(cacheKey, key -> {
                PlaceholderResult result = provider.resolve(new ChatPlaceholderContext(senderUuid, senderName, onlineSender, matcher, forDiscord)).orElse(null);
                boolean clickable = !forDiscord && result != null && result.getPreviewInventory() != null;
                return new ResolvedPlaceholder(result, clickable ? snapshotManager.store(result.getPreviewInventory(), result.getPreviewTitle(), snapshotTtlSupplier.getAsLong()) : null);
            }));
        }
        return resolved;
    }

    public void clearCache() {
        recentResults.clear();
    }

}
