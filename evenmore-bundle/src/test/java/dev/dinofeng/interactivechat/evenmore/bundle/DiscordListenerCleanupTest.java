package dev.dinofeng.interactivechat.evenmore.bundle;

import com.loohp.interactivechatdiscordsrvaddon.listeners.OutboundToDiscordEvents;
import dev.dinofeng.interactivechat.evenmore.core.snapshot.ReadOnlySnapshotManager;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredListener;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Turning the DiscordSRV module off must remove its Bukkit listeners, and only those. */
public class DiscordListenerCleanupTest {

    @Test
    void onlyDiscordListenersAreRemoved() {
        Plugin host = (Plugin) Proxy.newProxyInstance(Plugin.class.getClassLoader(), new Class<?>[] {Plugin.class}, (proxy, method, args) ->
                method.getName().equals("equals") ? proxy == args[0] : method.getName().equals("hashCode") ? (Object) 1 : null);
        ReadOnlySnapshotManager previewGuard = new ReadOnlySnapshotManager();
        register(host, new OutboundToDiscordEvents());
        register(host, previewGuard);

        DiscordSrvModule.unregisterDiscordListeners(host);

        List<RegisteredListener> left = HandlerList.getRegisteredListeners(host);
        assertEquals(1, left.size());
        assertSame(previewGuard, left.get(0).getListener());
    }

    private static void register(Plugin host, Listener listener) {
        PlayerDeathEvent.getHandlerList().register(new RegisteredListener(listener, (l, event) -> { }, EventPriority.NORMAL, host, false));
    }

}
