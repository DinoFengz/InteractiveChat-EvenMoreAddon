package dev.dinofeng.interactivechat.evenmore.core.crate;

/** Reads a reward's win chance as a percentage. */
final class CrateChance {

    private CrateChance() {
    }

    /** 0 means unknown: a raw weight is not a percentage, so it is never returned as one. */
    static double percent(Object crate, Object reward) {
        // ExcellentCrates: getRollChance
        Object chance = CrateOpenEventBridge.invokeNoArg(reward, "getRollChance", "getChance");
        if (chance == null) {
            // CrazyCrates: only the crate can turn a prize's weight into a percentage
            Object weight = CrateOpenEventBridge.invokeNoArg(reward, "getWeight");
            if (weight instanceof Number) {
                try {
                    chance = crate.getClass().getMethod("getChance", double.class).invoke(crate, ((Number) weight).doubleValue());
                } catch (Throwable ignored) {
                }
            }
        }
        return chance instanceof Number ? ((Number) chance).doubleValue() : 0.0;
    }

}
