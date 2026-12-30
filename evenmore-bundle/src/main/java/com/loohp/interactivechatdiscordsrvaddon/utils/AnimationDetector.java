/*
 * This file is part of InteractiveChat-EvenMoreAddon.
 *
 * Copyright (C) 2020 - 2025. LoohpJames <jamesloohp@gmail.com>
 * Copyright (C) 2020 - 2025. Contributors
 * Copyright (C) 2026. DinoFeng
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

package com.loohp.interactivechatdiscordsrvaddon.utils;

import com.loohp.interactivechat.libs.net.kyori.adventure.text.Component;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.TextComponent;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.TranslatableComponent;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.TranslationArgument;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.format.TextDecoration;
import com.loohp.interactivechatdiscordsrvaddon.objectholders.ToolTipComponent;
import dev.dinofeng.interactivechat.evenmore.api.EvenMoreAddonAPI;
import dev.dinofeng.interactivechat.evenmore.api.animation.AnimationPredicate;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import java.util.regex.Pattern;

public final class AnimationDetector {

    private static final Pattern RAW_OBFUSCATED_PATTERN = Pattern.compile("(?i)(?:[§&]k|<obfuscated>|<obf>)");
    private static final List<BiPredicate<ItemStack, List<ToolTipComponent<?>>>> CUSTOM_DETECTORS = new CopyOnWriteArrayList<>();

    private AnimationDetector() {
    }

    public static void registerCustomDetector(BiPredicate<ItemStack, List<ToolTipComponent<?>>> detector) {
        if (detector != null) {
            CUSTOM_DETECTORS.add(detector);
        }
    }

    public static boolean hasAnimatedContent(Component component) {
        if (component == null) {
            return false;
        }
        return containsObfuscated(component, false);
    }

    public static boolean hasAnimatedContent(List<ToolTipComponent<?>> toolTipComponents, ItemStack item) {
        if (toolTipComponents != null) {
            for (ToolTipComponent<?> tip : toolTipComponents) {
                if (tip != null && tip.getType().equals(ToolTipComponent.ToolTipType.TEXT)) {
                    Component comp = tip.getToolTipComponent(ToolTipComponent.ToolTipType.TEXT);
                    if (hasAnimatedContent(comp)) {
                        return true;
                    }
                }
            }
        }
        for (BiPredicate<ItemStack, List<ToolTipComponent<?>>> detector : CUSTOM_DETECTORS) {
            try {
                if (detector.test(item, toolTipComponents)) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            for (AnimationPredicate predicate : EvenMoreAddonAPI.get().getAnimationPredicates()) {
                if (predicate.isAnimated(item, toolTipComponents)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean containsObfuscated(Component component, boolean inheritedObfuscated) {
        TextDecoration.State state = component.decoration(TextDecoration.OBFUSCATED);
        boolean effectiveObfuscated = state == TextDecoration.State.TRUE || (state == TextDecoration.State.NOT_SET && inheritedObfuscated);

        if (component instanceof TextComponent) {
            String content = ((TextComponent) component).content();
            if (content != null && !content.isEmpty()) {
                if (effectiveObfuscated && !content.trim().isEmpty()) {
                    return true;
                }
                if (RAW_OBFUSCATED_PATTERN.matcher(content).find()) {
                    return true;
                }
            }
        } else if (component instanceof TranslatableComponent) {
            TranslatableComponent translatable = (TranslatableComponent) component;
            if (effectiveObfuscated) {
                return true;
            }
            for (TranslationArgument arg : translatable.arguments()) {
                if (containsObfuscated(arg.asComponent(), effectiveObfuscated)) {
                    return true;
                }
            }
        } else if (effectiveObfuscated) {
            return true;
        }

        for (Component child : component.children()) {
            if (containsObfuscated(child, effectiveObfuscated)) {
                return true;
            }
        }
        return false;
    }

}
