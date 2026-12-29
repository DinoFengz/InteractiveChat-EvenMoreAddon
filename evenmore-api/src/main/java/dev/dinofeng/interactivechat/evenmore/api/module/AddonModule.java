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
