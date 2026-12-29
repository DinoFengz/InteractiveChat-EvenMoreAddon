package dev.dinofeng.interactivechat.evenmore.core.crate;

import dev.dinofeng.interactivechat.evenmore.api.crate.CrateInfo;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateProvider;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateRewardInfo;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Reflection bridge for CrateReloaded (Hazebyte).
 */
public final class CrateReloadedProvider implements CrateProvider {

    @Override
    public String getId() {
        return "cratereloaded";
    }

    @Override
    public boolean isAvailable() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("CrateReloaded");
        return plugin != null && plugin.isEnabled() && getCrateController() != null;
    }

    @Override
    public List<String> getCrateIds() {
        Object controller = getCrateController();
        if (controller == null) {
            return Collections.emptyList();
        }
        Object crates = invokeNoArg(controller, "getCrates");
        List<String> ids = new ArrayList<>();
        if (crates instanceof Collection<?>) {
            for (Object crate : (Collection<?>) crates) {
                Object name = invokeNoArg(crate, "getCrateName", "getName");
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
        Object controller = getCrateController();
        if (controller == null) {
            return Optional.empty();
        }
        Object crate = invokeOneString(controller, crateId, "getCrate", "getCrateByName");
        if (crate == null) {
            return Optional.empty();
        }
        Object displayObj = invokeNoArg(crate, "getDisplayName", "getCrateName");
        String displayName = displayObj instanceof String ? (String) displayObj : crateId;
        ItemStack icon = extractItem(invokeNoArg(crate, "getItem"), Material.CHEST);

        List<CrateRewardInfo> rewards = new ArrayList<>();
        Object rewardList = invokeNoArg(crate, "getRewards");
        if (rewardList instanceof Collection<?>) {
            int idx = 0;
            for (Object reward : (Collection<?>) rewardList) {
                idx++;
                Object name = invokeNoArg(reward, "getDisplayName", "getName");
                Object chanceObj = invokeNoArg(reward, "getChance");
                double chance = chanceObj instanceof Number ? ((Number) chanceObj).doubleValue() : 0.0;
                ItemStack preview = extractItem(invokeNoArg(reward, "getDisplayItem", "getItem"), Material.PAPER);
                rewards.add(new CrateRewardInfo(
                        "reward_" + idx,
                        name instanceof String ? (String) name : ("Reward #" + idx),
                        chance,
                        preview
                ));
            }
        }

        return Optional.of(new CrateInfo(getId(), crateId, displayName, icon, rewards));
    }

    private Object getCrateController() {
        try {
            Class<?> api = Class.forName("com.hazebyte.crate.api.CrateAPI");
            Method m = api.getMethod("getCrateController");
            return m.invoke(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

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
