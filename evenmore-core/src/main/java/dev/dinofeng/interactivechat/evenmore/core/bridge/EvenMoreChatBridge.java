package dev.dinofeng.interactivechat.evenmore.core.bridge;

import com.loohp.interactivechat.api.events.PostPacketComponentProcessEvent;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.Component;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.TextReplacementConfig;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.event.ClickEvent;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.event.HoverEvent;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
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

import java.util.List;
import java.util.Map;
import java.util.Optional;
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

    private static final class CachedSnapshot {
        final String snapshotId;
        final long createdAt;

        CachedSnapshot(String snapshotId, long createdAt) {
            this.snapshotId = snapshotId;
            this.createdAt = createdAt;
        }
    }

    private final EvenMoreAddonAPI api;
    private final ReadOnlySnapshotManager snapshotManager;
    private final LongSupplier snapshotTtlSupplier;
    private final Map<String, CachedSnapshot> recentSnapshots = new ConcurrentHashMap<>();

    public EvenMoreChatBridge(EvenMoreAddonAPI api, ReadOnlySnapshotManager snapshotManager, LongSupplier snapshotTtlSupplier) {
        this.api = api;
        this.snapshotManager = snapshotManager;
        this.snapshotTtlSupplier = snapshotTtlSupplier;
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
        final String finalSenderName = senderName;

        long now = System.currentTimeMillis();
        recentSnapshots.entrySet().removeIf(e -> now - e.getValue().createdAt > 1500L);

        boolean changed = false;
        for (ChatPlaceholderProvider provider : providers) {
            Pattern pattern = provider.getPattern();
            if (pattern == null || !pattern.matcher(plain).find()) {
                continue;
            }
            String perm = provider.getPermission();
            if (perm != null && !perm.isEmpty() && onlineSender != null && !onlineSender.hasPermission(perm)) {
                continue;
            }

            final String providerId = provider.getId();
            TextReplacementConfig config = TextReplacementConfig.builder()
                    .match(pattern)
                    .replacement((matchResult, builder) -> {
                        Matcher matcher = pattern.matcher(matchResult.group(0));
                        if (!matcher.matches()) {
                            return builder;
                        }
                        ChatPlaceholderContext ctx = new ChatPlaceholderContext(senderUuid, finalSenderName, onlineSender, matcher, false);
                        Optional<PlaceholderResult> opt = provider.resolve(ctx);
                        if (!opt.isPresent()) {
                            return builder;
                        }
                        PlaceholderResult res = opt.get();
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

                        if (res.getPreviewInventory() != null) {
                            String cacheKey = senderUuid + ":" + providerId + ":" + matchResult.group(0);
                            CachedSnapshot cached = recentSnapshots.get(cacheKey);
                            String snapshotId;
                            if (cached != null) {
                                snapshotId = cached.snapshotId;
                            } else {
                                snapshotId = snapshotManager.store(res.getPreviewInventory(), snapshotTtlSupplier.getAsLong());
                                recentSnapshots.put(cacheKey, new CachedSnapshot(snapshotId, now));
                            }
                            display = display.clickEvent(ClickEvent.runCommand("/ema view " + snapshotId));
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

    public void clearCache() {
        recentSnapshots.clear();
    }

}
