/*
 * This file is part of InteractiveChatDiscordSrvAddon2.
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

package com.loohp.interactivechatdiscordsrvaddon.hooks.itemsadder;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class ItemsAdderHook {

    public static boolean isAvailable() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("ItemsAdder");
        return plugin != null && plugin.isEnabled();
    }

    public static String getItemsAdderResourcePackURL() {
        try {
            Class<?> iaClass = Class.forName("dev.lone.itemsadder.api.ItemsAdder");
            Method getPackUrl = iaClass.getMethod("getPackUrl", boolean.class);
            Object res = getPackUrl.invoke(null, false);
            if (res instanceof String) {
                String url = ((String) res).trim();
                return url.isEmpty() ? null : url;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static File getItemsAdderLocalPackFile() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("ItemsAdder");
        if (plugin != null) {
            File found = findPackFileInDirectory(plugin.getDataFolder());
            if (found != null) {
                return found;
            }
        }
        File defaultFolder = new File("plugins", "ItemsAdder");
        return findPackFileInDirectory(defaultFolder);
    }

    /**
     * Locates ItemsAdder's generated resource pack (output/generated.zip or any zip in output/,
     * falling back to data/resource_pack/ if unpacked).
     */
    public static File findPackFileInDirectory(File iaDataFolder) {
        if (iaDataFolder == null || !iaDataFolder.exists() || !iaDataFolder.isDirectory()) {
            return null;
        }
        File outputDir = new File(iaDataFolder, "output");
        File generatedZip = new File(outputDir, "generated.zip");
        if (isValidPackZip(generatedZip)) {
            return generatedZip;
        }

        List<File> validZips = new ArrayList<>();
        if (outputDir.exists() && outputDir.isDirectory()) {
            File[] files = outputDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (isValidPackZip(f)) {
                        validZips.add(f);
                    }
                }
            }
        }
        if (!validZips.isEmpty()) {
            validZips.sort(Comparator.comparingLong(File::lastModified).reversed());
            return validZips.get(0);
        }

        File unpackedDir = new File(new File(iaDataFolder, "data"), "resource_pack");
        if (unpackedDir.isDirectory()
                && new File(unpackedDir, "pack.mcmeta").isFile()
                && new File(unpackedDir, "assets").isDirectory()) {
            return unpackedDir;
        }
        return null;
    }

    private static boolean isValidPackZip(File file) {
        return file != null
                && file.isFile()
                && file.length() > 0
                && file.getName().toLowerCase(Locale.ROOT).endsWith(".zip");
    }

}
