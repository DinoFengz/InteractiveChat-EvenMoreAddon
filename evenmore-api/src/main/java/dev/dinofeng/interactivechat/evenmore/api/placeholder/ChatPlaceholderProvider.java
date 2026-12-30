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
package dev.dinofeng.interactivechat.evenmore.api.placeholder;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Open extension point allowing internal modules or third-party plugins to register
 * custom chat placeholders with hover text, clickable read-only GUI snapshots,
 * and automatic Discord embed rendering.
 */
public interface ChatPlaceholderProvider {

    /** Unique provider ID (e.g. "playervaultx", "excellentcrates", "my-plugin:stats"). */
    String getId();

    /** Regex pattern matching the placeholder token in chat. */
    Pattern getPattern();

    /** Higher priority runs earlier when patterns overlap. */
    default int getPriority() {
        return 0;
    }

    /** Optional Bukkit permission required for the sender; null means no permission check. */
    default String getPermission() {
        return null;
    }

    /**
     * Resolves a matched placeholder token.
     * Return {@link Optional#empty()} to leave the original text untouched.
     */
    Optional<PlaceholderResult> resolve(ChatPlaceholderContext context);

}
