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
