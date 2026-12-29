/*
 * This file is part of InteractiveChatDiscordSrvAddonPlus.
 *
 * Copyright (C) 2020 - 2025. LoohpJames <jamesloohp@gmail.com>
 * Copyright (C) 2020 - 2026. Contributors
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

    // Matches common unparsed MiniMessage tags such as <obfuscated>, </white>, <bold>, <c:#FA8D13>, <color:...>, <gradient:...>, <rainbow>, <reset>, etc.
    private static final Pattern MINIMESSAGE_TAG_PATTERN = Pattern.compile(
            "</?(?:[a-zA-Z_][a-zA-Z0-9_-]*(?::[^<>]*)?|#[0-9a-fA-F]{6})>"
    );

    private DiscordTextSanitizer() {
    }

    public static String stripUnparsedMiniMessageTags(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        String result = MINIMESSAGE_TAG_PATTERN.matcher(input).replaceAll("");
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
        // Avoid splitting a UTF-16 surrogate pair
        if (cutIndex > 0 && Character.isHighSurrogate(text.charAt(cutIndex - 1))) {
            cutIndex--;
        }
        return text.substring(0, cutIndex) + "...";
    }

}
