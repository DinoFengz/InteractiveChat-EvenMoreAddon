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
import dev.dinofeng.interactivechat.evenmore.api.animation.AnimationPredicate;
import dev.dinofeng.interactivechat.evenmore.api.module.AddonModule;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** An unloaded module JAR must leave nothing behind in the API, not even if the module forgets to clean up. */
public class ModuleUnloadTest {

    /** Registers things and never unregisters them. */
    public static class LeakyModule implements AddonModule {
        public String getId() { return "leaky"; }
        public String getDisplayName() { return "Leaky"; }
        public boolean isAvailable() { return true; }
        public void onEnable(Plugin owner) {
            EvenMoreAddonAPI.get().registerAnimationPredicate((item, tooltip) -> true);
            EvenMoreAddonAPI.get().registerCrateOpenListener(record -> { });
        }
    }

    @AfterEach
    void resetApi() {
        EvenMoreAddonAPI.setInstance(null);
    }

    @Test
    void unloadingAModuleJarRemovesEverythingItRegistered(@TempDir Path dir) throws Exception {
        EvenMoreAddonAPI api = new EvenMoreAddonAPI();
        EvenMoreAddonAPI.setInstance(api);
        AnimationPredicate fromAnotherPlugin = (item, tooltip) -> false;
        api.registerAnimationPredicate(fromAnotherPlugin);
        ModuleManager manager = new ModuleManager(pluginThatCannotSeeTheModule(), api, dir.toFile());

        assertTrue(manager.loadExternalJar(moduleJar(dir), true).isPresent());
        assertTrue(api.getModule("leaky").isPresent());
        assertEquals(2, api.getAnimationPredicates().size());

        assertTrue(manager.unloadExternalModule("leaky"));
        assertFalse(api.getModule("leaky").isPresent());
        assertEquals(1, api.getAnimationPredicates().size());
        assertSame(fromAnotherPlugin, api.getAnimationPredicates().get(0));
    }

    private static File moduleJar(Path dir) throws Exception {
        String classFile = LeakyModule.class.getName().replace('.', '/') + ".class";
        Path jar = dir.resolve("leaky.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar)); InputStream in = ModuleUnloadTest.class.getClassLoader().getResourceAsStream(classFile)) {
            out.putNextEntry(new JarEntry("module.yml"));
            out.write(("main: " + LeakyModule.class.getName()).getBytes(StandardCharsets.UTF_8));
            out.putNextEntry(new JarEntry(classFile));
            byte[] buffer = new byte[8192];
            for (int read = in.read(buffer); read > 0; read = in.read(buffer)) {
                out.write(buffer, 0, read);
            }
        }
        return jar.toFile();
    }

    /** Like on a real server, the module class exists only inside its own JAR. */
    private static Plugin pluginThatCannotSeeTheModule() {
        ClassLoader loader = new ClassLoader(ModuleUnloadTest.class.getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.equals(LeakyModule.class.getName())) {
                    throw new ClassNotFoundException(name);
                }
                return super.loadClass(name, resolve);
            }
        };
        return (Plugin) Proxy.newProxyInstance(loader, new Class<?>[] {Plugin.class}, (proxy, method, args) ->
                method.getName().equals("getLogger") ? Logger.getLogger("test") : null);
    }

}
