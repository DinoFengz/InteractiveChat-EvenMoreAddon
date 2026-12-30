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
package dev.dinofeng.interactivechat.evenmore.core.crate;

import dev.dinofeng.interactivechat.evenmore.api.crate.CrateInfo;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateProvider;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateRewardInfo;
import dev.dinofeng.interactivechat.evenmore.core.util.ReflectionUtils;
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
        Class<?> api = ReflectionUtils.findClass("com.hazebyte.crate.api.CrateAPI");
        return ReflectionUtils.invokeStaticNoArg(api, "getCrateController");
    }

    private static Object invokeNoArg(Object target, String... names) {
        return ReflectionUtils.invokeNoArg(target, names);
    }

    private static Object invokeOneString(Object target, String arg, String... names) {
        return ReflectionUtils.invokeOneString(target, arg, names);
    }

    private static ItemStack extractItem(Object obj, Material fallback) {
        ItemStack unwrapped = ReflectionUtils.unwrapItemStack(obj);
        return unwrapped != null ? unwrapped : new ItemStack(fallback);
    }

}
