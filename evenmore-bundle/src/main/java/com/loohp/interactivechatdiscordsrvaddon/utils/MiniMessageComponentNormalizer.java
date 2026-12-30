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
import com.loohp.interactivechat.libs.net.kyori.adventure.text.format.Style;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Automatically detects and parses raw MiniMessage tags (such as
 * {@code <b><gradient:#FFFFFF:#420000>Zangetsu</gradient></b>},
 * {@code <c:#FA8D13>}, {@code <obfuscated>}, {@code <!italic>}) and raw hex
 * color prefixes ({@code &#RRGGBB}, {@code #RRGGBBtext}) inside Adventure
 * {@link Component} trees so tooltips render real gradients, bold, and
 * animated obfuscated text instead of literal tag strings.
 */
public final class MiniMessageComponentNormalizer {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private static final Pattern MINIMESSAGE_TAG_PATTERN = Pattern.compile(
            "</?!?(?:[a-zA-Z_][a-zA-Z0-9_-]*(?::[^<>]*)?|#[0-9a-fA-F]{6})>"
    );

    // Matches &#RRGGBB or §#RRGGBB
    private static final Pattern PREFIXED_HEX_PATTERN = Pattern.compile(
            "(?i)[§&]#([0-9a-f]{6})"
    );

    // Matches bare #RRGGBB only when NOT inside a <...> tag (already split) and directly followed by non-whitespace
    private static final Pattern BARE_HEX_OUTSIDE_TAGS = Pattern.compile(
            "(?<![&§])#([0-9a-fA-F]{6})(?=\\S)"
    );

    private MiniMessageComponentNormalizer() {
    }

    public static boolean containsRawTags(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        // Single-pass fast path: avoid regex work on plain tooltip lines
        boolean hasAngle = false;
        boolean hasHash = false;
        for (int i = 0, len = text.length(); i < len; i++) {
            char c = text.charAt(i);
            if (c == '<') {
                hasAngle = true;
                break;
            } else if (c == '#') {
                hasHash = true;
            }
        }
        if (!hasAngle && !hasHash) {
            return false;
        }
        if (hasAngle && MINIMESSAGE_TAG_PATTERN.matcher(text).find()) {
            return true;
        }
        return hasHash && (PREFIXED_HEX_PATTERN.matcher(text).find()
                || BARE_HEX_OUTSIDE_TAGS.matcher(text).find());
    }

    /**
     * Recursively normalizes any raw MiniMessage / hex formatting inside a Component tree
     * into real styled Adventure components.
     */
    public static Component normalize(Component component) {
        if (component == null) {
            return null;
        }

        List<Component> oldChildren = component.children();
        List<Component> newChildren = null;
        if (!oldChildren.isEmpty()) {
            for (int i = 0; i < oldChildren.size(); i++) {
                Component child = oldChildren.get(i);
                Component normalizedChild = normalize(child);
                if (normalizedChild != child) {
                    if (newChildren == null) {
                        newChildren = new ArrayList<>(oldChildren);
                    }
                    newChildren.set(i, normalizedChild);
                }
            }
        }

        if (component instanceof TextComponent) {
            String content = ((TextComponent) component).content();
            if (containsRawTags(content)) {
                try {
                    String prepared = normalizeHexOutsideTags(content);
                    Component parsed = MINI_MESSAGE.deserialize(prepared);
                    Style baseStyle = component.style();
                    Component merged = Component.empty().style(baseStyle).append(parsed);
                    if (newChildren != null) {
                        merged = merged.children(newChildrenWithFirst(merged.children(), newChildren));
                    } else if (!oldChildren.isEmpty()) {
                        merged = merged.children(newChildrenWithFirst(merged.children(), oldChildren));
                    }
                    return merged;
                } catch (Throwable ignored) {
                    // Fall through to original component if malformed
                }
            }
        } else if (component instanceof TranslatableComponent) {
            TranslatableComponent trans = (TranslatableComponent) component;
            List<Component> args = trans.arguments().stream()
                    .map(arg -> normalize(arg.asComponent()))
                    .collect(java.util.stream.Collectors.toList());
            component = trans.arguments(args);
        }

        return newChildren != null ? component.children(newChildren) : component;
    }

    private static List<Component> newChildrenWithFirst(List<Component> parsedChildren, List<Component> originalChildren) {
        List<Component> combined = new ArrayList<>(parsedChildren.size() + originalChildren.size());
        combined.addAll(parsedChildren);
        combined.addAll(originalChildren);
        return combined;
    }

    private static String normalizeHexOutsideTags(String input) {
        String s = PREFIXED_HEX_PATTERN.matcher(input).replaceAll("<#$1>");
        // Split around <...> tags so we don't touch hex colors inside <gradient:#FFFFFF:#420000> or <c:#FA8D13>
        Matcher tagMatcher = MINIMESSAGE_TAG_PATTERN.matcher(s);
        StringBuffer out = new StringBuffer();
        int last = 0;
        while (tagMatcher.find()) {
            String before = s.substring(last, tagMatcher.start());
            if (!before.isEmpty()) {
                out.append(BARE_HEX_OUTSIDE_TAGS.matcher(before).replaceAll("<#$1>"));
            }
            out.append(tagMatcher.group());
            last = tagMatcher.end();
        }
        String tail = s.substring(last);
        if (!tail.isEmpty()) {
            out.append(BARE_HEX_OUTSIDE_TAGS.matcher(tail).replaceAll("<#$1>"));
        }
        return out.toString();
    }

}
