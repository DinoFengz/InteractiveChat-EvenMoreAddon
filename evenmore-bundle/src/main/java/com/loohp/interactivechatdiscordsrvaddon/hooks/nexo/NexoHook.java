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

package com.loohp.interactivechatdiscordsrvaddon.hooks.nexo;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Reflection bridge to Nexo so InteractiveChat-EvenMoreAddon can
 * automatically detect and load Nexo's generated resource pack (URL or local file)
 * without requiring a compile-time dependency on Nexo.
 */
public final class NexoHook {

    private static final String[] NEXO_MAIN_CLASSES = new String[] {
            "com.nexomc.nexo.NexoPlugin",
            "com.nexomc.nexo.api.NexoPack"
    };

    private NexoHook() {
    }

    public static boolean isAvailable() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("Nexo");
        return plugin != null && plugin.isEnabled();
    }

    public static String getNexoResourcePackURL() {
        // 1. Try NexoPlugin.instance().packServer().packUrl() / getPackUrl()
        for (String className : NEXO_MAIN_CLASSES) {
            try {
                Class<?> clazz = Class.forName(className);
                Object instance = invokeStaticNoArg(clazz, "instance", "getInstance");
                if (instance == null) {
                    continue;
                }
                Object packServer = invokeNoArg(instance, "packServer", "getPackServer");
                if (packServer != null) {
                    Object urlObj = invokeNoArg(packServer, "packUrl", "getPackUrl");
                    if (urlObj instanceof String) {
                        String url = ((String) urlObj).trim();
                        if (!url.isEmpty()) {
                            return url;
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static File getNexoLocalPackFile() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("Nexo");
        if (plugin != null) {
            File found = findPackFileInDirectory(plugin.getDataFolder());
            if (found != null) {
                return found;
            }
        }
        File defaultFolder = new File("plugins", "Nexo");
        return findPackFileInDirectory(defaultFolder);
    }

    /**
     * Locates the generated Nexo resource pack inside a Nexo plugin data folder.
     * Checks common output locations (pack/pack.zip, pack/output/*.zip, pack/generated.zip)
     * while ignoring pack/external_packs, and falls back to pack/ directory if it directly
     * contains pack.mcmeta and assets/.
     */
    public static File findPackFileInDirectory(File nexoDataFolder) {
        if (nexoDataFolder == null || !nexoDataFolder.exists() || !nexoDataFolder.isDirectory()) {
            return null;
        }
        File packDir = new File(nexoDataFolder, "pack");
        if (!packDir.exists() || !packDir.isDirectory()) {
            return null;
        }

        // First check canonical generated zip paths
        File[] directCandidates = new File[] {
                new File(packDir, "pack.zip"),
                new File(packDir, "generated.zip"),
                new File(new File(packDir, "output"), "pack.zip"),
                new File(new File(packDir, "output"), "generated.zip")
        };

        List<File> validZips = new ArrayList<>();
        for (File candidate : directCandidates) {
            if (isValidPackZip(candidate)) {
                validZips.add(candidate);
            }
        }

        // Scan pack/ and pack/output/ for any other generated zip (skip external_packs)
        collectZipsInDir(packDir, validZips);
        collectZipsInDir(new File(packDir, "output"), validZips);

        if (!validZips.isEmpty()) {
            validZips.sort(Comparator.comparingLong(File::lastModified).reversed());
            return validZips.get(0);
        }

        // Fallback: unpacked resource pack directory directly inside pack/
        if (isUnpackedResourcePackDir(packDir)) {
            return packDir;
        }
        File outputDir = new File(packDir, "output");
        if (isUnpackedResourcePackDir(outputDir)) {
            return outputDir;
        }
        return null;
    }

    private static void collectZipsInDir(File dir, List<File> out) {
        if (dir == null || !dir.exists() || !dir.isDirectory()) {
            return;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File f : files) {
            if (isValidPackZip(f) && !out.contains(f)) {
                out.add(f);
            }
        }
    }

    private static boolean isValidPackZip(File file) {
        return file != null
                && file.isFile()
                && file.length() > 0
                && file.getName().toLowerCase(Locale.ROOT).endsWith(".zip");
    }

    private static boolean isUnpackedResourcePackDir(File dir) {
        return dir != null
                && dir.isDirectory()
                && new File(dir, "pack.mcmeta").isFile()
                && new File(dir, "assets").isDirectory();
    }

    private static Object invokeStaticNoArg(Class<?> clazz, String... methodNames) {
        for (String name : methodNames) {
            try {
                Method m = clazz.getMethod(name);
                Object res = m.invoke(null);
                if (res != null) {
                    return res;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static Object invokeNoArg(Object target, String... methodNames) {
        Class<?> clazz = target.getClass();
        for (String name : methodNames) {
            try {
                Method m = clazz.getMethod(name);
                Object res = m.invoke(target);
                if (res != null) {
                    return res;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

}
