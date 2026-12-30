package dev.dinofeng.interactivechat.evenmore.core.crate;

import dev.dinofeng.interactivechat.evenmore.api.EvenMoreAddonAPI;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateOpenRecord;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.regex.Pattern;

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

    // Auto-strip all formatting formats: MiniMessage (including <!italic>, </!obfuscated>), §x hex, &#RRGGBB, bare #RRGGBB, legacy &/§ codes
    private static final Pattern MINIMESSAGE_TAG_PATTERN = Pattern.compile(
            "</?!?(?:[a-zA-Z_][a-zA-Z0-9_-]*(?::[^<>]*)?|#[0-9a-fA-F]{6})>"
    );
    private static final Pattern SECTION_HEX_PATTERN = Pattern.compile("(?i)[§&]x(?:[§&][0-9a-f]){6}");
    private static final Pattern PREFIXED_HEX_PATTERN = Pattern.compile("(?i)[§&]#[0-9a-f]{6}");
    private static final Pattern BARE_HEX_PREFIX_PATTERN = Pattern.compile("#[0-9a-fA-F]{6}(?=\\S)");
    private static final Pattern LEGACY_CODE_PATTERN = Pattern.compile("(?i)[§&][0-9a-fk-or]");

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
            double chance = CrateChance.percent(crate, reward);

            // Try multiple reward item getters (including NightItem / ItemProvider unwrapping & reward item lists)
            ItemStack rewardItem = extractItemRecursive(reward,
                    "getPreviewItem", "getPreview", "getDisplayItem", "getIcon", "getItem", "getItems", "getItemStack");
            // Fallback to crate icon if reward has no item (e.g. pure money/command reward)
            if (rewardItem == null) {
                rewardItem = extractItemRecursive(crate,
                        "getPreviewItem", "getRawItem", "getItem", "getBlockItem", "getIcon");
            }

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
                    stripAllFormatting(crateId),
                    stripAllFormatting(crateName),
                    stripAllFormatting(rewardName),
                    chance,
                    rewardItem
            );
            api.fireCrateOpen(record);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Unwraps ItemStack objects directly or via common wrapper types
     * (e.g. ExcellentCrates NightItem / ItemProvider) and Collections.
     */
    public static ItemStack unwrapItemStack(Object candidate) {
        if (candidate == null) {
            return null;
        }
        if (candidate instanceof ItemStack) {
            ItemStack stack = (ItemStack) candidate;
            return stack.getType() == Material.AIR ? null : stack.clone();
        }
        if (candidate instanceof Collection<?>) {
            for (Object elem : (Collection<?>) candidate) {
                ItemStack unwrapped = unwrapItemStack(elem);
                if (unwrapped != null) {
                    return unwrapped;
                }
            }
            return null;
        }
        // Try wrapper methods such as NightItem.getItemStack() / ItemProvider.build()
        for (String method : new String[] {"getItemStack", "toItemStack", "asItemStack", "build", "getItem"}) {
            try {
                Method m = candidate.getClass().getMethod(method);
                if (m.getParameterCount() == 0) {
                    Object inner = m.invoke(candidate);
                    if (inner != null && inner != candidate) {
                        ItemStack unwrapped = unwrapItemStack(inner);
                        if (unwrapped != null) {
                            return unwrapped;
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static String stripAllFormatting(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        String r = MINIMESSAGE_TAG_PATTERN.matcher(s).replaceAll("");
        r = SECTION_HEX_PATTERN.matcher(r).replaceAll("");
        r = PREFIXED_HEX_PATTERN.matcher(r).replaceAll("");
        r = BARE_HEX_PREFIX_PATTERN.matcher(r).replaceAll("");
        r = LEGACY_CODE_PATTERN.matcher(r).replaceAll("");
        return r.trim();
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

    private static ItemStack extractItemRecursive(Object obj, String... methodNames) {
        if (obj == null) {
            return null;
        }
        for (String method : methodNames) {
            try {
                Method m = obj.getClass().getMethod(method);
                if (m.getParameterCount() == 0) {
                    Object res = m.invoke(obj);
                    ItemStack unwrapped = unwrapItemStack(res);
                    if (unwrapped != null) {
                        return unwrapped;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    static Object invokeNoArg(Object target, String... names) {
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

}
