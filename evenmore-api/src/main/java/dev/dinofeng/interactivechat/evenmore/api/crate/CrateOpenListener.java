package dev.dinofeng.interactivechat.evenmore.api.crate;

/**
 * Listener notified whenever a player wins a reward from a supported crate plugin.
 */
@FunctionalInterface
public interface CrateOpenListener {

    void onCrateOpen(CrateOpenRecord record);

}
