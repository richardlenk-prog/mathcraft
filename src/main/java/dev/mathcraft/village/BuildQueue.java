package dev.mathcraft.village;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.List;
import java.util.function.Consumer;

/**
 * Warteschlange für Bauarbeiten. Häuser und Mauern werden nicht auf einmal gesetzt, sondern in Portionen
 * über mehrere Ticks, damit der Server nicht ruckelt.
 */
final class BuildQueue {
    /** Ein zu setzender Block. */
    record Placement(BlockPos pos, BlockState state) {
    }

    /** Eine Bauaufgabe. {@code onDone} bekommt true, wenn jeder Block gesetzt werden konnte (alle Chunks geladen). */
    static final class Task {
        final int villageId;
        final List<Placement> placements;
        final Consumer<Boolean> onDone;
        int cursor;
        boolean incomplete;

        Task(int villageId, List<Placement> placements, Consumer<Boolean> onDone) {
            this.villageId = villageId;
            this.placements = placements;
            this.onDone = onDone;
        }
    }

    private final ArrayDeque<Task> tasks = new ArrayDeque<>();

    void add(Task task) {
        tasks.add(task);
    }

    boolean isBusy(int villageId) {
        for (Task t : tasks) {
            if (t.villageId == villageId) {
                return true;
            }
        }
        return false;
    }

    boolean isEmpty() {
        return tasks.isEmpty();
    }

    void clear() {
        tasks.clear();
    }

    /** Setzt bis zu {@code budget} Blöcke. */
    void process(ServerLevel level, int budget) {
        int left = budget;
        while (left > 0 && !tasks.isEmpty()) {
            Task t = tasks.peek();
            while (t.cursor < t.placements.size() && left > 0) {
                Placement p = t.placements.get(t.cursor++);
                left--;
                if (!level.hasChunkAt(p.pos())) {
                    t.incomplete = true;
                    continue;
                }
                if (!level.getBlockState(p.pos()).equals(p.state())) {
                    level.setBlock(p.pos(), p.state(), Block.UPDATE_ALL);
                }
            }
            if (t.cursor >= t.placements.size()) {
                tasks.poll();
                t.onDone.accept(!t.incomplete);
            }
        }
    }
}
