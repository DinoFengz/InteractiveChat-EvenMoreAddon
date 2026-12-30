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
package dev.dinofeng.interactivechat.evenmore.api.resourcepack;

import java.io.File;
import java.util.Collections;
import java.util.List;

/**
 * Pluggable source of custom resource packs to load automatically into DiscordAddon rendering.
 */
public interface ResourcePackProvider {

    String getId();

    boolean isAvailable();

    /** Returns local resource pack zip files or unpacked resource pack directories to load. */
    default List<File> getLocalPacks() {
        return Collections.emptyList();
    }

    /** Optional direct URL to download a resource pack from if no local pack is used. */
    default String getPackUrl() {
        return null;
    }

}
