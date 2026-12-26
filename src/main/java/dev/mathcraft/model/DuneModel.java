package dev.mathcraft.model;

import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Wandernde Dünen nach dem Sand-Slab-Modell (Werner 1995), auf Blockhöhe heruntergebrochen:
 * <ol>
 *   <li><b>Saltation:</b> Ein Sandblock an der Oberfläche wird aufgenommen und ein paar Blöcke
 *       windabwärts getragen. Landet er auf Sand, bleibt er mit hoher Wahrscheinlichkeit liegen,
 *       auf nacktem Boden seltener (sonst hüpft er weiter).</li>
 *   <li><b>Windschatten:</b> Liegt direkt windaufwärts deutlich höherer Sand, wird nichts aufgenommen.</li>
 *   <li><b>Lawine:</b> Ist ein Sandblock mehrere Blöcke höher als sein tiefster Nachbar, rutscht er ab.</li>
 * </ol>
 * Die Klasse bewegt nie Masse aus dem Nichts: jede {@link Move} nimmt genau einen Block weg und
 * legt genau einen hin. Die Welt wird über {@link Field} gelesen.
 */
public final class DuneModel {

    /** Lesesicht auf die Welt. Höhe = y der ersten freien Zelle über der Oberfläche. */
    public interface Field {
        int height(int x, int z);

        /** Oberfläche ist Dünensand (der Aufrufer legt fest, was als "Düne" zählt). */
        boolean isSand(int x, int z);
    }

    /** Ein Block wird von der Oberfläche von (fromX, fromZ) auf die Oberfläche von (toX, toZ) gesetzt. */
    public record Move(int fromX, int fromZ, int toX, int toZ) {
    }

    private final int hop;
    private final int maxHops;
    private final double pSand;
    private final double pBare;
    private final int reposeDiff;

    public DuneModel(int hop, int maxHops, double pSand, double pBare, int reposeDiff) {
        this.hop = Math.max(1, hop);
        this.maxHops = Math.max(1, maxHops);
        this.pSand = pSand;
        this.pBare = pBare;
        this.reposeDiff = Math.max(2, reposeDiff);
    }

    public static DuneModel defaults() {
        return new DuneModel(3, 8, 0.6, 0.4, 3);
    }

    /** Ein Saltationsschritt für die Zelle (x, z). Leer, wenn nichts passiert. */
    public Optional<Move> saltate(Field f, int x, int z, double dirX, double dirZ, RandomGenerator rng) {
        if (!f.isSand(x, z)) {
            return Optional.empty();
        }
        int h = f.height(x, z);
        int upX = x - (int) Math.round(dirX);
        int upZ = z - (int) Math.round(dirZ);
        if (f.height(upX, upZ) >= h + 2) {
            return Optional.empty(); // Windschatten
        }
        for (int i = 1; i <= maxHops; i++) {
            int tx = x + (int) Math.round(dirX * hop * i);
            int tz = z + (int) Math.round(dirZ * hop * i);
            double p = f.isSand(tx, tz) ? pSand : pBare;
            if (rng.nextDouble() < p) {
                return Optional.of(new Move(x, z, tx, tz));
            }
        }
        return Optional.empty();
    }

    /** Lawinenschritt: rutscht ein Block zum tiefsten Nachbarn, wenn es zu steil ist. */
    public Optional<Move> relax(Field f, int x, int z) {
        if (!f.isSand(x, z)) {
            return Optional.empty();
        }
        int h = f.height(x, z);
        int[][] neighbours = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int bestX = 0;
        int bestZ = 0;
        int best = Integer.MAX_VALUE;
        for (int[] d : neighbours) {
            int nx = x + d[0];
            int nz = z + d[1];
            int nh = f.height(nx, nz);
            if (nh < best) {
                best = nh;
                bestX = nx;
                bestZ = nz;
            }
        }
        if (best != Integer.MAX_VALUE && h - best >= reposeDiff) {
            return Optional.of(new Move(x, z, bestX, bestZ));
        }
        return Optional.empty();
    }
}
