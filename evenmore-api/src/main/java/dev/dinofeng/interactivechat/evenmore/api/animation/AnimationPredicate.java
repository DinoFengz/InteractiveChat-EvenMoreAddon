package dev.dinofeng.interactivechat.evenmore.api.animation;

import org.bukkit.inventory.ItemStack;

/**
 * Predicate allowing third-party plugins to flag custom animated items/tooltips
 * for multi-frame GIF rendering in Discord embeds.
 */
@FunctionalInterface
public interface AnimationPredicate {

    boolean isAnimated(ItemStack item, Object tooltipComponents);

}
