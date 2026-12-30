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

import dev.dinofeng.interactivechat.evenmore.api.crate.CrateOpenRecord;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Players must see true odds, and mass opening must not flood the Discord channel. */
public class CrateNotificationTest {

    /** ExcellentCrates: two equal rewards of weight 10 are 50% each. */
    public static class ExcellentReward {
        public double getWeight() { return 10; }
        public double getRollChance() { return 50; }
    }

    /** CrazyCrates: the prize only knows its weight, the crate turns it into a percentage. */
    public static class CrazyPrize {
        public double getWeight() { return 10; }
    }

    public static class CrazyCrate {
        public double getChance(double weight) { return weight / 40 * 100; }
    }

    public static class ChanceOnlyReward {
        public double getChance() { return 12.5; }
    }

    @Test
    void oddsArePercentagesNeverRawWeights() {
        assertEquals(50, CrateChance.percent(new Object(), new ExcellentReward()));
        assertEquals(25, CrateChance.percent(new CrazyCrate(), new CrazyPrize()));
        assertEquals(12.5, CrateChance.percent(new Object(), new ChanceOnlyReward()));
        assertEquals(0, CrateChance.percent(new Object(), new CrazyPrize()), "0 means unknown");
        assertEquals(0, CrateChance.percent(null, null));
    }

    @Test
    void massOpeningIsOneMessagePerPlayerAndCrate() {
        List<Runnable> timers = new ArrayList<>();
        List<List<CrateOpenRecord>> sent = new ArrayList<>();
        CrateOpenBatcher batcher = new CrateOpenBatcher(timers::add, sent::add);
        UUID dino = UUID.randomUUID();
        for (int i = 0; i < 300; i++) {
            batcher.onCrateOpen(open(dino, "vote", "Diamond"));
        }
        batcher.onCrateOpen(open(dino, "rare", "Elytra"));
        batcher.onCrateOpen(open(UUID.randomUUID(), "vote", "Dirt"));
        assertTrue(sent.isEmpty());

        timers.forEach(Runnable::run);
        assertEquals(3, sent.size());
        assertEquals(300, sent.get(0).size());

        batcher.onCrateOpen(open(dino, "vote", "Dirt"));
        timers.get(timers.size() - 1).run();
        assertEquals(4, sent.size(), "later openings start a new message");
    }

    @Test
    void openingsAfterDisableAreDropped() {
        List<Runnable> timers = new ArrayList<>();
        List<List<CrateOpenRecord>> sent = new ArrayList<>();
        CrateOpenBatcher batcher = new CrateOpenBatcher(timers::add, sent::add);
        batcher.onCrateOpen(open(UUID.randomUUID(), "vote", "Dirt"));
        batcher.clear();
        timers.forEach(Runnable::run);
        assertTrue(sent.isEmpty());
    }

    @Test
    void sameRewardIsOneLineWithACount() {
        UUID dino = UUID.randomUUID();
        List<CrateOpenRecord> batch = new ArrayList<>();
        batch.add(open(dino, "vote", "Diamond"));
        batch.add(open(dino, "vote", "Dirt"));
        batch.add(open(dino, "vote", "Diamond"));
        assertEquals("Won Diamond x2\nWon Dirt", CrateOpenBatcher.describe(batch, record -> "Won " + record.getRewardName()));
    }

    private static CrateOpenRecord open(UUID player, String crate, String reward) {
        return new CrateOpenRecord("excellentcrates", player, "Dino", crate, crate, reward, 1, null);
    }

}
