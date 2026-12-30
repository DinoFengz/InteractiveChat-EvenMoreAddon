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

import dev.dinofeng.interactivechat.evenmore.api.crate.CrateOpenListener;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateOpenRecord;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Groups a player's openings of the same crate, so opening hundreds at once sends one message instead of hundreds.
 */
public final class CrateOpenBatcher implements CrateOpenListener {

    private final Map<String, List<CrateOpenRecord>> pending = new ConcurrentHashMap<>();
    private final Consumer<Runnable> runLater;
    private final Consumer<List<CrateOpenRecord>> sender;

    /** @param runLater runs the task after the time in which openings are grouped, never immediately */
    public CrateOpenBatcher(Consumer<Runnable> runLater, Consumer<List<CrateOpenRecord>> sender) {
        this.runLater = runLater;
        this.sender = sender;
    }

    @Override
    public void onCrateOpen(CrateOpenRecord record) {
        pending.compute(record.getPlayerUuid() + ":" + record.getCrateId(), (key, batch) -> {
            if (batch == null) {
                batch = new ArrayList<>();
                runLater.accept(() -> flush(key));
            }
            batch.add(record);
            return batch;
        });
    }

    private void flush(String key) {
        List<CrateOpenRecord> batch = pending.remove(key);
        if (batch != null) {
            sender.accept(batch);
        }
    }

    public void clear() {
        pending.clear();
    }

    /** One line per different opening, with a count if it happened more than once. */
    public static String describe(List<CrateOpenRecord> batch, Function<CrateOpenRecord, String> line) {
        return batch.stream()
                .collect(Collectors.groupingBy(line, LinkedHashMap::new, Collectors.counting()))
                .entrySet().stream()
                .map(e -> e.getValue() > 1 ? e.getKey() + " x" + e.getValue() : e.getKey())
                .collect(Collectors.joining("\n"));
    }

}
