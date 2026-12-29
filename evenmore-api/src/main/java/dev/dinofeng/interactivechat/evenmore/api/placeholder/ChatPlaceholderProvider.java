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
