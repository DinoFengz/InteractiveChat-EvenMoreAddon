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
