package dev.mathcraft.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Lawinen als Schneerutsch auf einem Höhenfeld. Eine "Körnung" ist eine Schneeschicht (1/8 Block).
 * Sie startet in einer beladenen Zelle und rutscht Schritt für Schritt zum steilsten Nachbarn
 * bergab, solange das Gefälle reicht; leichte Reibung bremst sie auf flachem Hang. Am Ende wird sie
 * auf der letzten Zelle abgelegt, die noch Platz hat. Masse wird nur verschoben, nie erzeugt.
 */
public final class SnowSlide {

    /** Lesesicht auf die Welt. */
    public interface Field {
        /** Höhe der Geländeoberkante (ohne Schnee). */
        int ground(int x, int z);

        /** Schneeschichten (0..8) oder -1, wenn dort kein Schnee liegen kann (nicht geladen, Wasser, Hindernis). */
        int snow(int x, int z);
    }

    /** Eine Schneeschicht wandert von (fromX, fromZ) nach (toX, toZ). */
    public record Move(int fromX, int fromZ, int toX, int toZ) {
    }

    private static final int[][] NEIGHBOURS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    private final int minDrop;
    private final int maxLayers;
    private final int maxSteps;

    public SnowSlide(int minDrop, int maxLayers, int maxSteps) {
        this.minDrop = Math.max(1, minDrop);
        this.maxLayers = Math.max(1, Math.min(8, maxLayers));
        this.maxSteps = Math.max(1, maxSteps);
    }

    public static SnowSlide defaults() {
        return new SnowSlide(1, 6, 24);
    }

    /** Größtes Gefälle zu einem Nachbarn. */
    public int steepness(Field f, int x, int z) {
        if (f.snow(x, z) < 0) {
            return 0;
        }
        int best = 0;
        for (int[] d : NEIGHBOURS) {
            int tx = x + d[0];
            int tz = z + d[1];
            if (f.snow(tx, tz) < 0) {
                continue;
            }
            best = Math.max(best, f.ground(x, z) - f.ground(tx, tz));
        }
        return best;
    }

    /** Beladen und steil genug, um abzugehen. */
    public boolean isLoaded(Field f, int x, int z, int minLayers) {
        return f.snow(x, z) >= minLayers && steepness(f, x, z) >= minDrop;
    }

    public Optional<Move> slideOne(Field f, int x, int z, RandomGenerator rng) {
        if (f.snow(x, z) < 1) {
            return Optional.empty();
        }
        int cx = x;
        int cz = z;
        List<int[]> path = new ArrayList<>();
        for (int step = 0; step < maxSteps; step++) {
            int bestDrop = minDrop - 1;
            int candidates = 0;
            int nx = cx;
            int nz = cz;
            for (int[] d : NEIGHBOURS) {
                int tx = cx + d[0];
                int tz = cz + d[1];
                if (f.snow(tx, tz) < 0) {
                    continue;
                }
                int drop = f.ground(cx, cz) - f.ground(tx, tz);
                if (drop < minDrop) {
                    continue;
                }
                if (drop > bestDrop) {
                    bestDrop = drop;
                    nx = tx;
                    nz = tz;
                    candidates = 1;
                } else if (drop == bestDrop) {
                    candidates++;
                    if (rng.nextInt(candidates) == 0) {
                        nx = tx;
                        nz = tz;
                    }
                }
            }
            if (candidates == 0) {
                break;
            }
            cx = nx;
            cz = nz;
            path.add(new int[]{cx, cz});
            if (bestDrop == minDrop && rng.nextDouble() < 0.12) {
                break; // flacher Hang: Reibung bremst
            }
        }
        for (int i = path.size() - 1; i >= 0; i--) {
            int[] c = path.get(i);
            if (f.snow(c[0], c[1]) < maxLayers) {
                return Optional.of(new Move(x, z, c[0], c[1]));
            }
        }
        return Optional.empty();
    }
}
