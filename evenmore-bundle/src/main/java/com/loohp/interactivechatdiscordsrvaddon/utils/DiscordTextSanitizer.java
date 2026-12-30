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

import java.util.regex.Pattern;

public final class DiscordTextSanitizer {

    public static final int DISCORD_TITLE_MAX_LENGTH = 256;
    public static final int DISCORD_AUTHOR_MAX_LENGTH = 256;
    public static final int DISCORD_FOOTER_MAX_LENGTH = 2048;
    public static final int DISCORD_DESCRIPTION_MAX_LENGTH = 4096;

    // Matches MiniMessage tags including negated forms like <!italic>, </!obfuscated>, <c:#FA8D13>, <#FA8D13>, <gradient:...>, etc.
    private static final Pattern MINIMESSAGE_TAG_PATTERN = Pattern.compile(
            "</?!?(?:[a-zA-Z_][a-zA-Z0-9_-]*(?::[^<>]*)?|#[0-9a-fA-F]{6})>"
    );

    // Matches Spigot/Bungee hex sequences like §x§0§0§F§4§F§B or &x&0&0&F&4&F&B
    private static final Pattern SECTION_HEX_PATTERN = Pattern.compile(
            "(?i)[§&]x(?:[§&][0-9a-f]){6}"
    );

    // Matches &#RRGGBB / §#RRGGBB
    private static final Pattern PREFIXED_HEX_PATTERN = Pattern.compile(
            "(?i)[§&]#[0-9a-f]{6}"
    );

    // Matches bare #RRGGBB color prefixes attached to text (e.g. #00F4FBv#17F0F6o#2EEBF1t#44E7ECe)
    private static final Pattern BARE_HEX_PREFIX_PATTERN = Pattern.compile(
            "#[0-9a-fA-F]{6}(?=\\S)"
    );

    // Matches legacy formatting codes like §a, &l, &k, §r, etc.
    private static final Pattern LEGACY_CODE_PATTERN = Pattern.compile(
            "(?i)[§&][0-9a-fk-or]"
    );

    private DiscordTextSanitizer() {
    }

    /**
     * Auto-detects and strips unparsed MiniMessage tags (including <!italic>, </!obfuscated>,
     * <c:#RRGGBB>, <gradient:...>), Spigot hex (§x§R...), &#RRGGBB, bare #RRGGBB prefixes,
     * and legacy &/§ color codes.
     */
    public static String stripUnparsedMiniMessageTags(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        // Single-pass fast path: skip all regexes when no formatting trigger chars exist
        boolean hasAngle = false;
        boolean hasHash = false;
        boolean hasAmpOrSection = false;
        for (int i = 0, len = input.length(); i < len; i++) {
            char c = input.charAt(i);
            if (c == '<') {
                hasAngle = true;
            } else if (c == '#') {
                hasHash = true;
            } else if (c == '&' || c == '§') {
                hasAmpOrSection = true;
            }
            if (hasAngle && hasHash && hasAmpOrSection) {
                break;
            }
        }
        if (!hasAngle && !hasHash && !hasAmpOrSection) {
            return input;
        }
        String result = input;
        if (hasAngle) {
            result = MINIMESSAGE_TAG_PATTERN.matcher(result).replaceAll("");
        }
        if (hasAmpOrSection) {
            result = SECTION_HEX_PATTERN.matcher(result).replaceAll("");
            if (hasHash) {
                result = PREFIXED_HEX_PATTERN.matcher(result).replaceAll("");
            }
        }
        if (hasHash) {
            result = BARE_HEX_PREFIX_PATTERN.matcher(result).replaceAll("");
        }
        if (hasAmpOrSection) {
            result = LEGACY_CODE_PATTERN.matcher(result).replaceAll("");
        }
        return result.trim().isEmpty() ? input : result;
    }

    public static String sanitizeEmbedTitle(String title, boolean stripMiniMessage) {
        if (title == null) {
            return null;
        }
        String cleaned = stripMiniMessage ? stripUnparsedMiniMessageTags(title) : title;
        return truncateSafely(cleaned, DISCORD_TITLE_MAX_LENGTH);
    }

    public static String sanitizeAuthorName(String authorName, boolean stripMiniMessage) {
        if (authorName == null) {
            return null;
        }
        String cleaned = stripMiniMessage ? stripUnparsedMiniMessageTags(authorName) : authorName;
        return truncateSafely(cleaned, DISCORD_AUTHOR_MAX_LENGTH);
    }

    public static String sanitizeFooter(String footer, boolean stripMiniMessage) {
        if (footer == null) {
            return null;
        }
        String cleaned = stripMiniMessage ? stripUnparsedMiniMessageTags(footer) : footer;
        return truncateSafely(cleaned, DISCORD_FOOTER_MAX_LENGTH);
    }

    public static String sanitizeDescription(String description, boolean stripMiniMessage) {
        if (description == null) {
            return null;
        }
        String cleaned = stripMiniMessage ? stripUnparsedMiniMessageTags(description) : description;
        return truncateSafely(cleaned, DISCORD_DESCRIPTION_MAX_LENGTH);
    }

    public static String truncateSafely(String text, int maxLength) {
        if (text == null || text.length() <= maxLength) {
            return text;
        }
        if (maxLength <= 3) {
            return text.substring(0, Math.max(0, maxLength));
        }
        int cutIndex = maxLength - 3;
        if (cutIndex > 0 && Character.isHighSurrogate(text.charAt(cutIndex - 1))) {
            cutIndex--;
        }
        return text.substring(0, cutIndex) + "...";
    }

}
