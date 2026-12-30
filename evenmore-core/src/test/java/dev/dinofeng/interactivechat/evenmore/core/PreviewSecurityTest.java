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

import com.drtshock.playervaults.vaultmanagement.VaultManager;
import com.loohp.interactivechat.api.events.PostPacketComponentProcessEvent;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.Component;
import dev.dinofeng.interactivechat.evenmore.api.EvenMoreAddonAPI;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.ChatPlaceholderContext;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.ChatPlaceholderProvider;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.PlaceholderResult;
import dev.dinofeng.interactivechat.evenmore.api.vault.VaultProvider;
import dev.dinofeng.interactivechat.evenmore.core.bridge.EvenMoreChatBridge;
import dev.dinofeng.interactivechat.evenmore.core.snapshot.ReadOnlySnapshotManager;
import dev.dinofeng.interactivechat.evenmore.core.vault.PlayerVaultXProvider;
import dev.dinofeng.interactivechat.evenmore.core.vault.VaultModule;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Previews must not hand out items, leak vaults, or let one message load vaults without limit. */
public class PreviewSecurityTest {

    private static final UUID SENDER = UUID.randomUUID();
    private static final Map<UUID, Player> ONLINE = new HashMap<>();
    private static final Map<Inventory, String> TITLES = new HashMap<>();
    private static Thread mainThread;
    private static ExecutorService main;

    private final EvenMoreAddonAPI api = new EvenMoreAddonAPI();
    private final ReadOnlySnapshotManager snapshots = new ReadOnlySnapshotManager();
    private final EvenMoreChatBridge bridge = new EvenMoreChatBridge(api, snapshots, () -> 300L);
    private final AtomicInteger loads = new AtomicInteger();

    @BeforeAll
    static void startFakeServer() {
        main = Executors.newSingleThreadExecutor(r -> mainThread = new Thread(r, "main server thread"));
        Plugin enabledPlugin = fake(Plugin.class, "isEnabled", true);
        BukkitScheduler scheduler = fake(BukkitScheduler.class, "runTask", (Function<Object[], Object>) a -> {
            main.execute((Runnable) a[1]);
            return null;
        });
        Bukkit.setServer(fake(Server.class,
                "getLogger", Logger.getLogger("test"),
                "getName", "test",
                "getVersion", "test",
                "getBukkitVersion", "1.20.6-R0.1-SNAPSHOT",
                "getPlayer", (Function<Object[], Object>) a -> ONLINE.get(a[0]),
                "getOfflinePlayer", (Function<Object[], Object>) a -> fake(OfflinePlayer.class, "getName", "Dino", "getPlayer", ONLINE.get(a[0])),
                "getOnlinePlayers", (Function<Object[], Object>) a -> ONLINE.values(),
                "isPrimaryThread", (Function<Object[], Object>) a -> Thread.currentThread() == mainThread,
                "getPluginManager", fake(PluginManager.class, "getPlugin", enabledPlugin),
                "getScheduler", scheduler,
                "createInventory", (Function<Object[], Object>) a -> {
                    Inventory created = inventory((InventoryHolder) a[0], (Integer) a[1]);
                    TITLES.put(created, (String) a[2]);
                    return created;
                }));
    }

    @AfterAll
    static void stopFakeServer() {
        main.shutdownNow();
    }

    @BeforeEach
    void noOneOnline() {
        ONLINE.clear();
    }

    @Test
    void unloadingClosesOpenPreviewsOnly() {
        AtomicBoolean previewClosed = new AtomicBoolean();
        AtomicBoolean chestClosed = new AtomicBoolean();
        join(UUID.randomUUID(), viewing(inventory(new ReadOnlySnapshotManager.PreviewHolder("pv"), 27)), previewClosed);
        join(UUID.randomUUID(), viewing(inventory(null, 27)), chestClosed);

        snapshots.clear();

        assertTrue(previewClosed.get(), "preview stays open without its click guard");
        assertFalse(chestClosed.get(), "unrelated inventory was closed");
    }

    @Test
    void previewFromThirdPartyModuleIsReadOnly() {
        join(SENDER, null, new AtomicBoolean());
        Inventory original = inventory(null, 27);
        original.setItem(3, new ItemStack(Material.DIAMOND));
        api.registerPlaceholder(new ChatPlaceholderProvider() {
            public String getId() { return "third-party"; }
            public Pattern getPattern() { return Pattern.compile("\\[gui\\]"); }
            public Optional<PlaceholderResult> resolve(ChatPlaceholderContext context) {
                return Optional.of(PlaceholderResult.builder("gui").previewInventory(original, "My GUI").build());
            }
        });

        Inventory opened = snapshots.get(snapshotId(send("[gui]")));

        assertTrue(clickIsCancelled(opened), "items can be taken out of the preview");
        assertNotSame(original, opened);
        assertEquals(Material.DIAMOND, opened.getItem(3).getType());
        assertEquals("My GUI", TITLES.get(opened));
    }

    @Test
    void previewLeavesNoLiveVaultBehindAndLoadsOnMainThread() {
        join(SENDER, null, new AtomicBoolean());
        VaultManager manager = VaultManager.getInstance();
        manager.vault = inventory(null, 54);

        Inventory preview = new PlayerVaultXProvider().loadSnapshot(SENDER, 1, "Vault");

        assertNotNull(preview);
        assertTrue(manager.openInventories.isEmpty(), "stale live vault left in PlayerVaultsX");
        assertSame(mainThread, manager.loadedOn);
    }

    @Test
    void repeatedPlaceholderIsLoadedOnceForAllReceivers() {
        join(SENDER, null, new AtomicBoolean());
        enableVaults(true, null);
        StringBuilder message = new StringBuilder();
        for (int i = 0; i < 51; i++) {
            message.append("[pv1]");
        }
        for (int receiver = 0; receiver < 100; receiver++) {
            assertNotNull(snapshotId(send(message.toString())));
        }
        assertEquals(1, loads.get());
    }

    @Test
    void differentPlaceholdersInOneMessageAreLimited() {
        join(SENDER, null, new AtomicBoolean());
        enableVaults(true, null);
        StringBuilder message = new StringBuilder();
        for (int i = 1; i <= 30; i++) {
            message.append("[pv").append(i).append("]");
        }
        send(message.toString());
        assertEquals(5, loads.get());
    }

    @Test
    void senderWithoutVaultAccessIsDenied() {
        join(SENDER, null, new AtomicBoolean());
        enableVaults(false, null);
        send("[pv1]");
        assertEquals(0, loads.get());
    }

    @Test
    void senderOnAnotherServerIsDeniedByChatPermission() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("Modules.PlayerVaultX.CheckVaultPermission", false);
        enableVaults(true, config);
        send("[pv1]");
        assertEquals(0, loads.get());
    }

    @Test
    void senderOnAnotherServerIsDeniedByVaultPermission() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("Modules.PlayerVaultX.RequirePermission", false);
        enableVaults(true, config);
        send("[pv1]");
        assertEquals(0, loads.get());
    }

    @Test
    void ownPlaceholdersAreTaggedWithTheirSender() {
        join(SENDER, null, new AtomicBoolean());
        enableVaults(true, null);
        assertEquals("look [pv1] <chat=" + SENDER + ">", chat("look [pv1]"));
        assertEquals("hello", chat("hello"));
        String taggedByInteractiveChat = "<chat=" + SENDER + ":[item]:> [pv1]";
        assertEquals(taggedByInteractiveChat, chat(taggedByInteractiveChat));
    }

    private String chat(String message) {
        AsyncPlayerChatEvent event = new AsyncPlayerChatEvent(true, ONLINE.get(SENDER), message, new HashSet<>());
        bridge.onChat(event);
        return event.getMessage();
    }

    private void enableVaults(boolean hasAccess, YamlConfiguration config) {
        api.registerVaultProvider(new VaultProvider() {
            public String getId() { return "test"; }
            public boolean isAvailable() { return true; }
            public boolean hasAccess(Player player, int vaultNumber) { return hasAccess; }
            public Inventory loadSnapshot(UUID ownerUuid, int vaultNumber, String title) {
                loads.incrementAndGet();
                return ReadOnlySnapshotManager.createReadOnlyInventory(27, title, "test");
            }
        });
        VaultModule module = new VaultModule(api, () -> config);
        module.onReload();
        api.registerPlaceholder(module);
    }

    /** One receiver's copy of a chat message, the way InteractiveChat hands it to the addon. */
    private Component send(String message) {
        PostPacketComponentProcessEvent event = new PostPacketComponentProcessEvent(true, fake(Player.class), Component.text(message), SENDER);
        bridge.onPostPacketComponentProcess(event);
        return event.getComponent();
    }

    private static String snapshotId(Component component) {
        Matcher matcher = Pattern.compile("/ema view (\\w+)").matcher(component.toString());
        return matcher.find() ? matcher.group(1) : null;
    }

    private boolean clickIsCancelled(Inventory top) {
        InventoryClickEvent event = new InventoryClickEvent(viewing(top), InventoryType.SlotType.CONTAINER, 0, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        snapshots.onClick(event);
        return event.isCancelled();
    }

    private static void join(UUID uuid, InventoryView view, AtomicBoolean closed) {
        ONLINE.put(uuid, fake(Player.class,
                "getUniqueId", uuid,
                "getName", "Dino",
                "hasPermission", true,
                "getOpenInventory", view,
                "closeInventory", (Function<Object[], Object>) a -> {
                    closed.set(true);
                    return null;
                }));
    }

    private static InventoryView viewing(Inventory top) {
        return new InventoryView() {
            public Inventory getTopInventory() { return top; }
            public Inventory getBottomInventory() { return inventory(null, 36); }
            public HumanEntity getPlayer() { return null; }
            public InventoryType getType() { return InventoryType.CHEST; }
            public String getTitle() { return ""; }
            public String getOriginalTitle() { return ""; }
            public void setTitle(String title) { }
        };
    }

    private static Inventory inventory(InventoryHolder holder, int size) {
        List<ItemStack> items = new ArrayList<>(Arrays.asList(new ItemStack[size]));
        return fake(Inventory.class,
                "getHolder", holder,
                "getSize", size,
                "getContents", (Function<Object[], Object>) a -> items.toArray(new ItemStack[0]),
                "getItem", (Function<Object[], Object>) a -> items.get((Integer) a[0]),
                "setItem", (Function<Object[], Object>) a -> items.set((Integer) a[0], (ItemStack) a[1]));
    }

    /** Fakes a Bukkit interface: name/value pairs, a Function value computes the answer from the arguments. */
    @SuppressWarnings("unchecked")
    private static <T> T fake(Class<T> type, Object... answers) {
        Map<String, Object> byName = new HashMap<>();
        for (int i = 0; i < answers.length; i += 2) {
            byName.put((String) answers[i], answers[i + 1]);
        }
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            Object answer = byName.get(method.getName());
            if (answer instanceof Function) {
                answer = ((Function<Object[], Object>) answer).apply(args);
            }
            Class<?> returns = method.getReturnType();
            if (returns == void.class) {
                return null;
            }
            if (answer != null) {
                return answer;
            }
            switch (method.getName()) {
                case "hashCode":
                    return System.identityHashCode(proxy);
                case "equals":
                    return proxy == args[0];
                case "toString":
                    return type.getSimpleName();
                default:
                    return returns == boolean.class ? (Object) false : returns == int.class ? (Object) 0 : null;
            }
        });
    }

}
