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
package dev.dinofeng.interactivechat.evenmore.core.module;

import dev.dinofeng.interactivechat.evenmore.api.EvenMoreAddonAPI;
import dev.dinofeng.interactivechat.evenmore.api.module.AddonModule;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.logging.Level;

/**
 * Hot-pluggable module lifecycle manager.
 * Supports enabling, disabling, reloading built-in modules and dynamically loading/unloading
 * external addon JARs from {@code plugins/InteractiveChatEvenMoreAddon/modules/*.jar}
 * without restarting the server.
 */
public final class ModuleManager {

    public static final class ModuleRecord {
        private final AddonModule module;
        private final boolean external;
        private final File sourceJar;
        private final URLClassLoader classLoader;
        private volatile boolean enabled;

        ModuleRecord(AddonModule module, boolean external, File sourceJar, URLClassLoader classLoader) {
            this.module = module;
            this.external = external;
            this.sourceJar = sourceJar;
            this.classLoader = classLoader;
            this.enabled = false;
        }

        public AddonModule getModule() {
            return module;
        }

        public boolean isExternal() {
            return external;
        }

        public File getSourceJar() {
            return sourceJar;
        }

        public boolean isEnabled() {
            return enabled;
        }
    }

    private final Plugin owner;
    private final EvenMoreAddonAPI api;
    private final File modulesDir;
    private final Map<String, ModuleRecord> records = new ConcurrentHashMap<>();

    public ModuleManager(Plugin owner, EvenMoreAddonAPI api, File modulesDir) {
        this.owner = owner;
        this.api = api;
        this.modulesDir = modulesDir;
        if (modulesDir != null && !modulesDir.exists()) {
            modulesDir.mkdirs();
        }
    }

    public void registerBuiltin(AddonModule module) {
        if (module == null || module.getId() == null) {
            return;
        }
        String key = module.getId().toLowerCase(Locale.ROOT);
        records.put(key, new ModuleRecord(module, false, null, null));
        api.registerModule(module);
    }

    public boolean enableModule(String id) {
        ModuleRecord record = findRecord(id);
        if (record == null) {
            return false;
        }
        if (record.enabled) {
            return true;
        }
        if (!record.module.isAvailable()) {
            owner.getLogger().warning("[EvenMoreAddon] Module '" + record.module.getId() + "' prerequisites are not available; skipping enable.");
            return false;
        }
        try {
            record.module.onEnable(owner);
            record.enabled = true;
            owner.getLogger().info("[EvenMoreAddon] Enabled module: " + record.module.getDisplayName() + " (" + record.module.getId() + ")");
            return true;
        } catch (Throwable t) {
            owner.getLogger().log(Level.SEVERE, "[EvenMoreAddon] Failed to enable module '" + record.module.getId() + "'", t);
            return false;
        }
    }

    public boolean disableModule(String id) {
        ModuleRecord record = findRecord(id);
        if (record == null || !record.enabled) {
            return false;
        }
        try {
            record.module.onDisable();
        } catch (Throwable t) {
            owner.getLogger().log(Level.WARNING, "[EvenMoreAddon] Error while disabling module '" + record.module.getId() + "'", t);
        } finally {
            record.enabled = false;
            owner.getLogger().info("[EvenMoreAddon] Disabled module: " + record.module.getDisplayName() + " (" + record.module.getId() + ")");
        }
        return true;
    }

    public boolean reloadModule(String id) {
        ModuleRecord record = findRecord(id);
        if (record == null) {
            return false;
        }
        if (record.external && record.sourceJar != null && record.sourceJar.exists()) {
            File jar = record.sourceJar;
            unloadExternalModule(id);
            return loadExternalJar(jar, true).isPresent();
        }
        if (record.enabled) {
            try {
                record.module.onReload();
                return true;
            } catch (Throwable t) {
                owner.getLogger().log(Level.SEVERE, "[EvenMoreAddon] Failed to reload module '" + record.module.getId() + "'", t);
                return false;
            }
        }
        return enableModule(id);
    }

    /**
     * Scans the {@code modules/} directory and hot-loads any new external addon JARs
     * containing a {@code module.yml} with {@code main: <fully.qualified.AddonModule>}.
     */
    public List<String> scanAndLoadExternalModules() {
        List<String> loadedIds = new ArrayList<>();
        if (modulesDir == null || !modulesDir.exists() || !modulesDir.isDirectory()) {
            return loadedIds;
        }
        File[] files = modulesDir.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".jar"));
        if (files == null) {
            return loadedIds;
        }
        for (File jar : files) {
            if (isJarLoaded(jar)) {
                continue;
            }
            loadExternalJar(jar, true).ifPresent(loadedIds::add);
        }
        return loadedIds;
    }

    public Optional<String> loadExternalJar(File jarFile, boolean autoEnable) {
        if (jarFile == null || !jarFile.isFile()) {
            return Optional.empty();
        }
        String mainClass;
        try (JarFile jf = new JarFile(jarFile)) {
            JarEntry descEntry = jf.getJarEntry("module.yml");
            if (descEntry == null) {
                owner.getLogger().warning("[EvenMoreAddon] Ignoring module jar without module.yml: " + jarFile.getName());
                return Optional.empty();
            }
            try (InputStream is = jf.getInputStream(descEntry);
                 InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                YamlConfiguration yml = YamlConfiguration.loadConfiguration(reader);
                mainClass = yml.getString("main");
            }
        } catch (Throwable t) {
            owner.getLogger().log(Level.SEVERE, "[EvenMoreAddon] Failed to inspect module jar: " + jarFile.getName(), t);
            return Optional.empty();
        }

        if (mainClass == null || mainClass.trim().isEmpty()) {
            owner.getLogger().warning("[EvenMoreAddon] module.yml missing 'main' class in: " + jarFile.getName());
            return Optional.empty();
        }

        URLClassLoader loader = null;
        try {
            loader = new URLClassLoader(new URL[] {jarFile.toURI().toURL()}, owner.getClass().getClassLoader());
            Class<?> clazz = Class.forName(mainClass.trim(), true, loader);
            if (!AddonModule.class.isAssignableFrom(clazz)) {
                loader.close();
                owner.getLogger().warning("[EvenMoreAddon] Module main class does not implement AddonModule: " + mainClass);
                return Optional.empty();
            }
            AddonModule module = (AddonModule) clazz.getDeclaredConstructor().newInstance();
            String id = module.getId().toLowerCase(Locale.ROOT);
            if (records.containsKey(id)) {
                unloadExternalModule(id);
            }
            ModuleRecord record = new ModuleRecord(module, true, jarFile, loader);
            records.put(id, record);
            api.registerModule(module);
            if (autoEnable) {
                enableModule(id);
            }
            owner.getLogger().info("[EvenMoreAddon] Hot-loaded external module jar: " + jarFile.getName() + " -> " + id);
            return Optional.of(id);
        } catch (Throwable t) {
            if (loader != null) {
                try {
                    loader.close();
                } catch (Throwable ignored) {
                }
            }
            owner.getLogger().log(Level.SEVERE, "[EvenMoreAddon] Failed to hot-load module jar: " + jarFile.getName(), t);
            return Optional.empty();
        }
    }

    public boolean unloadExternalModule(String id) {
        ModuleRecord record = findRecord(id);
        if (record == null || !record.external) {
            return false;
        }
        disableModule(id);
        records.remove(id.toLowerCase(Locale.ROOT));
        if (record.classLoader != null) {
            api.unregisterAll(record.classLoader);
            try {
                record.classLoader.close();
            } catch (Throwable ignored) {
            }
        }
        return true;
    }

    public void disableAll() {
        for (String id : new ArrayList<>(records.keySet())) {
            ModuleRecord record = records.get(id);
            if (record == null) {
                continue;
            }
            if (record.external) {
                unloadExternalModule(id);
            } else {
                disableModule(id);
            }
        }
    }

    public Collection<ModuleRecord> getRecords() {
        return Collections.unmodifiableCollection(records.values());
    }

    public Optional<ModuleRecord> getRecord(String id) {
        return Optional.ofNullable(findRecord(id));
    }

    private ModuleRecord findRecord(String id) {
        return id == null ? null : records.get(id.toLowerCase(Locale.ROOT));
    }

    private boolean isJarLoaded(File jar) {
        String abs = jar.getAbsolutePath();
        for (ModuleRecord r : records.values()) {
            if (r.external && r.sourceJar != null && r.sourceJar.getAbsolutePath().equalsIgnoreCase(abs)) {
                return true;
            }
        }
        return false;
    }

}
