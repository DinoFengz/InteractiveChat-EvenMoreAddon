package dev.dinofeng.interactivechat.evenmore.core.crate;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import dev.dinofeng.interactivechat.evenmore.api.crate.CrateInfo;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateProvider;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateRewardInfo;

/**
 * Reflection bridge for CrazyCrates (supports modern CratesProvider.api() and legacy API).
 */
public final class CrazyCratesProvider implements CrateProvider {

    @Override
    public String getId() {
        return "crazycrates";
    }

    @Override
    public boolean isAvailable() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("CrazyCrates");
        return plugin != null && plugin.isEnabled() && getApi() != null;
    }

    @Override
    public List<String> getCrateIds() {
        Object api = getApi();
        if (api == null) {
            return Collections.emptyList();
        }
        Object manager = invokeNoArg(api, "getCrateManager");
        Object crates = invokeNoArg(manager != null ? manager : api, "getCrates", "getCrateList");
        List<String> ids = new ArrayList<>();
        if (crates instanceof Collection<?>) {
            for (Object crate : (Collection<?>) crates) {
                Object name = invokeNoArg(crate, "getName", "getFileName");
                if (name instanceof String) {
                    ids.add((String) name);
                }
            }
        }
        return ids;
    }

    @Override
    public Optional<CrateInfo> getCrate(String crateId) {
        if (crateId == null || crateId.isEmpty()) {
            return Optional.empty();
        }
        Object api = getApi();
        if (api == null) {
            return Optional.empty();
        }
        Object manager = invokeNoArg(api, "getCrateManager");
        Object crate = invokeOneString(manager != null ? manager : api, crateId, "getCrateFromName", "getCrate");
        if (crate == null) {
            return Optional.empty();
        }
        Object nameObj = invokeNoArg(crate, "getName");
        String displayName = nameObj instanceof String ? (String) nameObj : crateId;
        ItemStack icon = extractItem(invokeNoArg(crate, "getPreviewItem", "getKey"), Material.CHEST);

        List<CrateRewardInfo> rewards = new ArrayList<>();
        Object prizes = invokeNoArg(crate, "getPrizes");
        if (prizes instanceof Collection<?>) {
            int idx = 0;
            for (Object prize : (Collection<?>) prizes) {
                idx++;
                Object pName = invokeNoArg(prize, "getPrizeName", "getSectionName");
                double chance = CrateChance.percent(crate, prize);
                ItemStack preview = extractItem(invokeNoArg(prize, "getDisplayItem"), Material.PAPER);
                rewards.add(new CrateRewardInfo(
                        "prize_" + idx,
                        pName instanceof String ? (String) pName : ("Prize #" + idx),
                        chance,
                        preview
                ));
            }
        }

        return Optional.of(new CrateInfo(getId(), crateId, displayName, icon, rewards));
    }

    @Override
    public int getVirtualKeyCount(UUID playerUuid, String crateId) {
        if (playerUuid == null || crateId == null) {
            return 0;
        }
        Object api = getApi();
        if (api == null) {
            return 0;
        }
        Object userManager = invokeNoArg(api, "getUserManager");
        if (userManager == null) {
            return 0;
        }
        try {
            Method m = userManager.getClass().getMethod("getVirtualKeys", UUID.class, String.class);
            Object res = m.invoke(userManager, playerUuid, crateId);
            if (res instanceof Number) {
                return ((Number) res).intValue();
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    @Override
    public Map<String, Integer> getAllVirtualKeys(UUID playerUuid) {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (String id : getCrateIds()) {
            int count = getVirtualKeyCount(playerUuid, id);
            if (count > 0) {
                map.put(id, count);
            }
        }
        return map;
    }

    @SuppressWarnings("UseSpecificCatch")
    private Object getApi() {
        for (String cls : new String[] {
                "com.crazycrew.crazycrates.api.CratesProvider",
                "com.badbones69.crazycrates.api.CratesProvider"
        }) {
            try {
                Class<?> c = Class.forName(cls);
                Method m = c.getMethod("api");
                Object res = m.invoke(null);
                if (res != null) {
                    return res;
                }
            } catch (Throwable ignored) {
            }
        }
        return Bukkit.getPluginManager().getPlugin("CrazyCrates");
    }

    @SuppressWarnings("UseSpecificCatch")
    private static Object invokeNoArg(Object target, String... names) {
        if (target == null) {
            return null;
        }
        for (String n : names) {
            try {
                Method m = target.getClass().getMethod(n);
                Object res = m.invoke(target);
                if (res != null) {
                    return res;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    @SuppressWarnings("UseSpecificCatch")
    private static Object invokeOneString(Object target, String arg, String... names) {
        if (target == null) {
            return null;
        }
        for (String n : names) {
            try {
                Method m = target.getClass().getMethod(n, String.class);
                Object res = m.invoke(target, arg);
                if (res != null) {
                    return res;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static ItemStack extractItem(Object obj, Material fallback) {
        if (obj instanceof ItemStack) {
            return ((ItemStack) obj).clone();
        }
        return new ItemStack(fallback);
    }

}
