package dev.dinofeng.interactivechat.evenmore.core.crate;

import dev.dinofeng.interactivechat.evenmore.api.EvenMoreAddonAPI;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateOpenRecord;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

/**
 * Registers reflection-based Bukkit event listeners for mainstream crate plugins
 * (ExcellentCrates, CrazyCrates, CrateReloaded) and dispatches normalized
 * {@link CrateOpenRecord} events through {@link EvenMoreAddonAPI}.
 */
public final class CrateOpenEventBridge implements Listener {

    private static final String[] EXCELLENT_CRATES_EVENTS = new String[] {
            "su.nightexpress.excellentcrates.api.event.CrateObtainRewardEvent"
    };

    private static final String[] CRAZY_CRATES_EVENTS = new String[] {
            "com.crazycrew.crazycrates.api.events.PlayerPrizeEvent",
            "me.badbones69.crazycrates.api.events.PlayerPrizeEvent"
    };

    private static final String[] CRATE_RELOADED_EVENTS = new String[] {
            "com.hazebyte.crate.api.event.CrateClaimEvent"
    };

    private final EvenMoreAddonAPI api;

    public CrateOpenEventBridge(EvenMoreAddonAPI api) {
        this.api = api;
    }

    public int registerAll(Plugin owner) {
        int count = 0;
        for (String cls : EXCELLENT_CRATES_EVENTS) {
            if (tryRegister(owner, cls, "excellentcrates")) {
                count++;
            }
        }
        for (String cls : CRAZY_CRATES_EVENTS) {
            if (tryRegister(owner, cls, "crazycrates")) {
                count++;
            }
        }
        for (String cls : CRATE_RELOADED_EVENTS) {
            if (tryRegister(owner, cls, "cratereloaded")) {
                count++;
            }
        }
        return count;
    }

    public void unregisterAll() {
        HandlerList.unregisterAll(this);
    }

    @SuppressWarnings("unchecked")
    private boolean tryRegister(Plugin owner, String eventClassName, String providerId) {
        try {
            Class<?> raw = Class.forName(eventClassName);
            if (!Event.class.isAssignableFrom(raw)) {
                return false;
            }
            Class<? extends Event> eventClass = (Class<? extends Event>) raw;
            Bukkit.getPluginManager().registerEvent(
                    eventClass,
                    this,
                    EventPriority.MONITOR,
                    (listener, event) -> handleEvent(providerId, event),
                    owner,
                    true
            );
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void handleEvent(String providerId, Event event) {
        try {
            Player player = extractPlayer(event);
            if (player == null) {
                return;
            }
            Object crate = invokeNoArg(event, "getCrate", "getCrateName");
            String crateId = extractString(crate, "getId", "getName", "getCrateName");
            String crateName = extractString(crate, "getName", "getDisplayName", "getId", "getCrateName");
            if (crateName == null || crateName.isEmpty()) {
                crateName = crateId != null ? crateId : "Crate";
            }
            if (crateId == null || crateId.isEmpty()) {
                crateId = crateName;
            }

            Object reward = invokeNoArg(event, "getReward", "getPrize");
            String rewardName = extractString(reward, "getName", "getDisplayName", "getPrizeName", "getId", "getSectionName");
            double chance = extractDouble(reward, "getWeight", "getChance");
            ItemStack rewardItem = extractItem(reward, "getPreviewItem", "getPreview", "getDisplayItem", "getItem");

            if ((rewardName == null || rewardName.isEmpty()) && rewardItem != null && rewardItem.getItemMeta() != null && rewardItem.getItemMeta().hasDisplayName()) {
                rewardName = rewardItem.getItemMeta().getDisplayName();
            }
            if (rewardName == null || rewardName.isEmpty()) {
                rewardName = rewardItem != null ? rewardItem.getType().name() : "Reward";
            }

            CrateOpenRecord record = new CrateOpenRecord(
                    providerId,
                    player.getUniqueId(),
                    player.getName(),
                    strip(crateId),
                    strip(crateName),
                    strip(rewardName),
                    chance,
                    rewardItem
            );
            api.fireCrateOpen(record);
        } catch (Throwable ignored) {
        }
    }

    private static Player extractPlayer(Event event) {
        Object p = invokeNoArg(event, "getPlayer", "getWho");
        return p instanceof Player ? (Player) p : null;
    }

    private static String extractString(Object obj, String... methodNames) {
        if (obj == null) {
            return null;
        }
        if (obj instanceof String) {
            return (String) obj;
        }
        Object res = invokeNoArg(obj, methodNames);
        return res instanceof String ? (String) res : null;
    }

    private static double extractDouble(Object obj, String... methodNames) {
        if (obj == null) {
            return 0.0;
        }
        Object res = invokeNoArg(obj, methodNames);
        return res instanceof Number ? ((Number) res).doubleValue() : 0.0;
    }

    private static ItemStack extractItem(Object obj, String... methodNames) {
        if (obj == null) {
            return null;
        }
        Object res = invokeNoArg(obj, methodNames);
        return res instanceof ItemStack ? ((ItemStack) res).clone() : null;
    }

    private static Object invokeNoArg(Object target, String... names) {
        if (target == null) {
            return null;
        }
        for (String name : names) {
            try {
                Method m = target.getClass().getMethod(name);
                Object res = m.invoke(target);
                if (res != null) {
                    return res;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static String strip(String s) {
        return s == null ? "" : ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&', s));
    }

}
