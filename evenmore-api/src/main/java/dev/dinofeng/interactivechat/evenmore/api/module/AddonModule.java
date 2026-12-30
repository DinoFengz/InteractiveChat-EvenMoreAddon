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
package dev.dinofeng.interactivechat.evenmore.api.module;

import org.bukkit.plugin.Plugin;

/**
 * Lifecycle contract for modular addons inside InteractiveChat-EvenMoreAddon.
 */
public interface AddonModule {

    /** Unique module identifier (e.g. "playervaultx", "crates", "discordsrv-plus"). */
    String getId();

    /** Human-readable module name. */
    String getDisplayName();

    /** Returns true if required external plugins/conditions are met. */
    boolean isAvailable();

    /** Called when the module is enabled. */
    void onEnable(Plugin owner);

    /** Called when configuration is reloaded. */
    default void onReload() {
    }

    /** Called when the module is disabled. */
    default void onDisable() {
    }

}
