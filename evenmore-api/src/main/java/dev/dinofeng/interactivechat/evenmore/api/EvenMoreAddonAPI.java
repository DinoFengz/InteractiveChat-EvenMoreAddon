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
package dev.dinofeng.interactivechat.evenmore.api;

import dev.dinofeng.interactivechat.evenmore.api.animation.AnimationPredicate;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateOpenListener;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateOpenRecord;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateProvider;
import dev.dinofeng.interactivechat.evenmore.api.module.AddonModule;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.ChatPlaceholderProvider;
import dev.dinofeng.interactivechat.evenmore.api.resourcepack.ResourcePackProvider;
import dev.dinofeng.interactivechat.evenmore.api.vault.VaultProvider;
import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Central open API registry for InteractiveChat-EvenMoreAddon.
 * Accessible statically via {@link #get()} or through Bukkit's {@link org.bukkit.plugin.ServicesManager}.
 */
public final class EvenMoreAddonAPI {

    private static volatile EvenMoreAddonAPI instance;

    private final Map<String, AddonModule> modules = new ConcurrentHashMap<>();
    private final List<ChatPlaceholderProvider> placeholderProviders = new CopyOnWriteArrayList<>();
    private final Map<String, VaultProvider> vaultProviders = new ConcurrentHashMap<>();
    private final Map<String, CrateProvider> crateProviders = new ConcurrentHashMap<>();
    private final List<CrateOpenListener> crateOpenListeners = new CopyOnWriteArrayList<>();
    private final List<AnimationPredicate> animationPredicates = new CopyOnWriteArrayList<>();
    private final Map<String, ResourcePackProvider> resourcePackProviders = new ConcurrentHashMap<>();

    public static EvenMoreAddonAPI get() {
        if (instance == null) {
            RegisteredServiceProvider<EvenMoreAddonAPI> reg = null;
            try {
                if (Bukkit.getServer() != null) {
                    reg = Bukkit.getServicesManager().getRegistration(EvenMoreAddonAPI.class);
                }
            } catch (Throwable ignored) {
            }
            if (reg != null && reg.getProvider() != null) {
                instance = reg.getProvider();
            } else {
                synchronized (EvenMoreAddonAPI.class) {
                    if (instance == null) {
                        instance = new EvenMoreAddonAPI();
                    }
                }
            }
        }
        return instance;
    }

    public static void setInstance(EvenMoreAddonAPI api) {
        instance = api;
    }

    // ---- Modules ----

    public void registerModule(AddonModule module) {
        if (module != null && module.getId() != null) {
            modules.put(module.getId().toLowerCase(), module);
        }
    }

    public Optional<AddonModule> getModule(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(modules.get(id.toLowerCase()));
    }

    public Collection<AddonModule> getModules() {
        return Collections.unmodifiableCollection(modules.values());
    }

    // ---- Chat Placeholders ----

    public void registerPlaceholder(ChatPlaceholderProvider provider) {
        if (provider == null || provider.getId() == null) {
            return;
        }
        unregisterPlaceholder(provider.getId());
        placeholderProviders.add(provider);
    }

    public boolean unregisterPlaceholder(String id) {
        if (id == null) {
            return false;
        }
        return placeholderProviders.removeIf(p -> p.getId().equalsIgnoreCase(id));
    }

    public List<ChatPlaceholderProvider> getPlaceholderProviders() {
        return placeholderProviders.stream()
                .sorted(Comparator.comparingInt(ChatPlaceholderProvider::getPriority).reversed())
                .collect(Collectors.toList());
    }

    // ---- Vault Providers ----

    public void registerVaultProvider(VaultProvider provider) {
        if (provider != null && provider.getId() != null) {
            vaultProviders.put(provider.getId().toLowerCase(), provider);
        }
    }

    public boolean unregisterVaultProvider(String id) {
        return id != null && vaultProviders.remove(id.toLowerCase()) != null;
    }

    public Collection<VaultProvider> getVaultProviders() {
        return Collections.unmodifiableCollection(vaultProviders.values());
    }

    public Optional<VaultProvider> getFirstAvailableVaultProvider() {
        return vaultProviders.values().stream().filter(VaultProvider::isAvailable).findFirst();
    }

    // ---- Crate Providers ----

    public void registerCrateProvider(CrateProvider provider) {
        if (provider != null && provider.getId() != null) {
            crateProviders.put(provider.getId().toLowerCase(), provider);
        }
    }

    public boolean unregisterCrateProvider(String id) {
        return id != null && crateProviders.remove(id.toLowerCase()) != null;
    }

    public Collection<CrateProvider> getCrateProviders() {
        return Collections.unmodifiableCollection(crateProviders.values());
    }

    public List<CrateProvider> getAvailableCrateProviders() {
        return crateProviders.values().stream()
                .filter(CrateProvider::isAvailable)
                .collect(Collectors.toList());
    }

    // ---- Crate Open Notifications ----

    public void registerCrateOpenListener(CrateOpenListener listener) {
        if (listener != null) {
            crateOpenListeners.add(listener);
        }
    }

    public boolean unregisterCrateOpenListener(CrateOpenListener listener) {
        return listener != null && crateOpenListeners.remove(listener);
    }

    public void fireCrateOpen(CrateOpenRecord record) {
        if (record == null) {
            return;
        }
        for (CrateOpenListener listener : crateOpenListeners) {
            try {
                listener.onCrateOpen(record);
            } catch (Throwable ignored) {
            }
        }
    }

    // ---- Animation Predicates ----

    public void registerAnimationPredicate(AnimationPredicate predicate) {
        if (predicate != null) {
            animationPredicates.add(predicate);
        }
    }

    public boolean unregisterAnimationPredicate(AnimationPredicate predicate) {
        return predicate != null && animationPredicates.remove(predicate);
    }

    public List<AnimationPredicate> getAnimationPredicates() {
        return Collections.unmodifiableList(animationPredicates);
    }

    // ---- Resource Pack Providers ----

    public void registerResourcePackProvider(ResourcePackProvider provider) {
        if (provider != null && provider.getId() != null) {
            resourcePackProviders.put(provider.getId().toLowerCase(), provider);
        }
    }

    public boolean unregisterResourcePackProvider(String id) {
        return id != null && resourcePackProviders.remove(id.toLowerCase()) != null;
    }

    public Collection<ResourcePackProvider> getResourcePackProviders() {
        return Collections.unmodifiableCollection(resourcePackProviders.values());
    }

    // ---- Cleanup ----

    /** Unregisters everything whose class was loaded by the given class loader, for example an unloaded module JAR. */
    public void unregisterAll(ClassLoader loader) {
        Predicate<Object> fromLoader = registered -> registered.getClass().getClassLoader() == loader;
        modules.values().removeIf(fromLoader);
        placeholderProviders.removeIf(fromLoader);
        vaultProviders.values().removeIf(fromLoader);
        crateProviders.values().removeIf(fromLoader);
        crateOpenListeners.removeIf(fromLoader);
        animationPredicates.removeIf(fromLoader);
        resourcePackProviders.values().removeIf(fromLoader);
    }

}
