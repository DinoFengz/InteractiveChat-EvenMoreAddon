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
package com.loohp.interactivechatdiscordsrvaddon.listeners;

import com.loohp.interactivechat.libs.net.kyori.adventure.text.Component;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import com.loohp.interactivechat.objectholders.ICPlayer;
import dev.dinofeng.interactivechat.evenmore.api.EvenMoreAddonAPI;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.ChatPlaceholderContext;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.ChatPlaceholderProvider;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.PlaceholderResult;
import dev.dinofeng.interactivechat.evenmore.core.bridge.EvenMoreChatBridge;
import dev.dinofeng.interactivechat.evenmore.core.snapshot.ReadOnlySnapshotManager;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Vaults reach Discord through the vault module only, with one image per different placeholder and a limit. */
public class OutboundApiPlaceholdersTest {

    private final ICPlayer sender = new ICPlayer("*invalid", "Dino", UUID.randomUUID(), true, 0, 0, null, null, false) { };
    private String permission;

    @BeforeAll
    static void startFakeServer() {
        OfflinePlayer offline = fake(OfflinePlayer.class, "getName", "Dino");
        Bukkit.setServer(fake(Server.class, "getLogger", Logger.getLogger("test"), "getName", "test", "getVersion", "test", "getBukkitVersion", "test", "getOfflinePlayer", offline));
    }

    @BeforeEach
    void noPendingImages() {
        OutboundToDiscordEvents.DATA.clear();
        permission = null;
    }

    @Test
    void repeatedVaultIsRenderedOnce() {
        String text = toDiscord("look [pv1] [pv1] [pv1]", Collections.singletonList(vaults()));
        assertEquals(1, OutboundToDiscordEvents.DATA.size());
        assertTrue(text.startsWith("look <vault 1> <vault 1> <vault 1><ICD="), text);
    }

    @Test
    void imagesPerMessageAreLimited() {
        toDiscord("[pv1][pv2][pv3][pv4][pv5][pv6][pv7][pv8]", Collections.singletonList(vaults()));
        assertEquals(5, OutboundToDiscordEvents.DATA.size());
    }

    @Test
    void disabledVaultModuleSharesNothing() {
        assertEquals("[pv1]", toDiscord("[pv1]", Collections.emptyList()));
        assertTrue(OutboundToDiscordEvents.DATA.isEmpty());
    }

    @Test
    void senderOnAnotherServerIsDenied() {
        permission = "interactivechat.module.vault";
        assertEquals("[pv1]", toDiscord("[pv1]", Collections.singletonList(vaults())));
        assertTrue(OutboundToDiscordEvents.DATA.isEmpty());
    }

    private String toDiscord(String message, List<ChatPlaceholderProvider> providers) {
        EvenMoreChatBridge bridge = new EvenMoreChatBridge(new EvenMoreAddonAPI(), new ReadOnlySnapshotManager(), () -> 300L);
        return PlainTextComponentSerializer.plainText().serialize(
                OutboundToDiscordEvents.applyApiPlaceholders(bridge, providers, sender, Component.text(message), message, false));
    }

    private ChatPlaceholderProvider vaults() {
        Inventory inventory = fake(Inventory.class);
        return new ChatPlaceholderProvider() {
            public String getId() { return "playervaultx"; }
            public Pattern getPattern() { return Pattern.compile("\\[pv(\\d+)\\]"); }
            public String getPermission() { return permission; }
            public Optional<PlaceholderResult> resolve(ChatPlaceholderContext context) {
                return Optional.of(PlaceholderResult.builder("<vault " + context.group(1) + ">").previewInventory(inventory, "Vault").build());
            }
        };
    }

    /** Fakes a Bukkit interface from method name/answer pairs; everything else answers null. */
    private static <T> T fake(Class<T> type, Object... answers) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            int i = Arrays.asList(answers).indexOf(method.getName());
            return i < 0 ? null : answers[i + 1];
        }));
    }

}
