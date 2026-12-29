package dev.dinofeng.interactivechat.evenmore.core.crate;

import dev.dinofeng.interactivechat.evenmore.api.crate.CrateInfo;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateProvider;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateRewardInfo;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Reflection bridge for ExcellentCrates (supports modern ServicesManager API and legacy CratesAPI).
 */
public final class ExcellentCratesProvider implements CrateProvider {

    @Override
    public String getId() {
        return "excellentcrates";
    }

    @Override
    public boolean isAvailable() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("ExcellentCrates");
        return plugin != null && plugin.isEnabled() && getCrateManager() != null;
    }

    @Override
    public List<String> getCrateIds() {
        Object manager = getCrateManager();
        if (manager == null) {
            return Collections.emptyList();
        }
        Object res = invokeNoArg(manager, "getCrateIds", "getCrates");
        List<String> ids = new ArrayList<>();
        if (res instanceof Collection<?>) {
            for (Object entry : (Collection<?>) res) {
                if (entry instanceof String) {
                    ids.add((String) entry);
                } else if (entry != null) {
                    Object id = invokeNoArg(entry, "getId");
                    if (id instanceof String) {
                        ids.add((String) id);
                    }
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
        Object manager = getCrateManager();
        if (manager == null) {
            return Optional.empty();
        }
        Object crate = invokeOneString(manager, crateId, "getCrateById", "getCrate");
        if (crate == null) {
            return Optional.empty();
        }

        Object nameObj = invokeNoArg(crate, "getName", "getId");
        String displayName = nameObj instanceof String ? (String) nameObj : crateId;
        ItemStack icon = extractItemStack(invokeNoArg(crate, "getRawItem", "getItem", "getBlockItem"), Material.CHEST);

        List<CrateRewardInfo> rewards = new ArrayList<>();
        Object rewardList = invokeNoArg(crate, "getRewards", "getRewardList");
        if (rewardList instanceof Collection<?>) {
            for (Object reward : (Collection<?>) rewardList) {
                if (reward == null) {
                    continue;
                }
                Object rIdObj = invokeNoArg(reward, "getId");
                Object rNameObj = invokeNoArg(reward, "getName", "getId");
                Object weightObj = invokeNoArg(reward, "getWeight", "getChance");
                double chance = weightObj instanceof Number ? ((Number) weightObj).doubleValue() : 0.0;
                ItemStack preview = extractItemStack(invokeNoArg(reward, "getPreviewItem", "getPreview", "getItem"), Material.PAPER);
                rewards.add(new CrateRewardInfo(
                        rIdObj instanceof String ? (String) rIdObj : "reward",
                        rNameObj instanceof String ? (String) rNameObj : "Reward",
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
        Object apiOrPlugin = getApiOrPlugin();
        if (apiOrPlugin == null) {
            return 0;
        }
        try {
            Object keyManager = invokeNoArg(apiOrPlugin, "getKeyManager");
            if (keyManager == null) {
                return 0;
            }
            Object key = invokeOneString(keyManager, crateId, "getKeyById", "getKey");
            if (key == null) {
                return 0;
            }
            for (Method m : keyManager.getClass().getMethods()) {
                if (m.getName().equals("getKeysAmount") && m.getParameterCount() == 2) {
                    Class<?>[] params = m.getParameterTypes();
                    if (params[0].isAssignableFrom(org.bukkit.entity.Player.class)) {
                        org.bukkit.entity.Player online = Bukkit.getPlayer(playerUuid);
                        if (online != null) {
                            Object res = m.invoke(keyManager, online, key);
                            if (res instanceof Number) {
                                return ((Number) res).intValue();
                            }
                        }
                    } else if (params[0].equals(UUID.class)) {
                        Object res = m.invoke(keyManager, playerUuid, key);
                        if (res instanceof Number) {
                            return ((Number) res).intValue();
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    @Override
    public Map<String, Integer> getAllVirtualKeys(UUID playerUuid) {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (String crateId : getCrateIds()) {
            int count = getVirtualKeyCount(playerUuid, crateId);
            if (count > 0) {
                result.put(crateId, count);
            }
        }
        return result;
    }

    private Object getApiOrPlugin() {
        // 1. Modern ServicesManager API
        try {
            Class<?> apiClass = Class.forName("su.nightexpress.excellentcrates.api.ExcellentCratesAPI");
            RegisteredServiceProvider<?> reg = Bukkit.getServicesManager().getRegistration(apiClass);
            if (reg != null && reg.getProvider() != null) {
                return reg.getProvider();
            }
        } catch (Throwable ignored) {
        }
        // 2. Legacy static CratesAPI
        for (String cls : new String[] {
                "su.nightexpress.excellentcrates.CratesAPI",
                "su.nightexpress.excellentcrates.ExcellentCrates"
        }) {
            try {
                Class<?> c = Class.forName(cls);
                for (String mName : new String[] {"getInstance", "getPlugin"}) {
                    try {
                        Method m = c.getMethod(mName);
                        Object res = m.invoke(null);
                        if (res != null) {
                            return res;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return Bukkit.getPluginManager().getPlugin("ExcellentCrates");
    }

    private Object getCrateManager() {
        Object api = getApiOrPlugin();
        if (api == null) {
            return null;
        }
        return invokeNoArg(api, "getCrateManager");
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

    private static ItemStack extractItemStack(Object obj, Material fallback) {
        if (obj instanceof ItemStack) {
            return ((ItemStack) obj).clone();
        }
        return new ItemStack(fallback);
    }

}
