package dev.mathcraft.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Wo neue Häuser hinkommen. Rund um die Dorfmitte (die Glocke) liegt ein Raster aus Bauplätzen,
 * die von innen nach außen vergeben werden. Reine Mathematik, kennt kein Minecraft.
 *
 * <p>Richtungen: 0 = Norden (-z), 1 = Osten (+x), 2 = Süden (+z), 3 = Westen (-x).
 */
public final class VillageLayout {
    private VillageLayout() {
    }

    /** Abstand der Bauplatz-Mitten voneinander. Ein Haus samt Dach braucht höchstens 9 Blöcke. */
    public static final int PLOT = 11;
    /** Größter Abstand eines Hausrandes von der Bauplatz-Mitte (Dachüberstand eingerechnet). */
    public static final int HOUSE_REACH = 4;
    /** So weit liegen Bauplätze ohne Stadtmauer höchstens von der Mitte entfernt. */
    public static final int OPEN_RADIUS = 44;

    /** Ein Bauplatz: Mitte relativ zur Dorfmitte und Richtung, in die die Haustür schaut (zur Mitte hin). */
    public record Plot(int index, int dx, int dz, int facing) {
        /** Abstand der Mitte von der Dorfmitte im Schachbrettmaß. */
        public int distance() {
            return Math.max(Math.abs(dx), Math.abs(dz));
        }
    }

    /** Alle Bauplätze, deren Mitte höchstens {@code maxCentreDistance} (Schachbrettmaß) von der Dorfmitte entfernt ist. */
    public static List<Plot> plots(int maxCentreDistance) {
        int k = Math.max(0, maxCentreDistance) / PLOT;
        List<int[]> cells = new ArrayList<>();
        for (int j = -k; j <= k; j++) {
            for (int i = -k; i <= k; i++) {
                if (i != 0 || j != 0) {
                    cells.add(new int[]{i, j});
                }
            }
        }
        cells.sort(Comparator
                .comparingInt((int[] c) -> c[0] * c[0] + c[1] * c[1])
                .thenComparingDouble(c -> Math.atan2(c[1], c[0])));
        List<Plot> out = new ArrayList<>(cells.size());
        for (int n = 0; n < cells.size(); n++) {
            int dx = cells.get(n)[0] * PLOT;
            int dz = cells.get(n)[1] * PLOT;
            out.add(new Plot(n, dx, dz, facingToCentre(dx, dz)));
        }
        return out;
    }

    /** Richtung von einem Punkt zur Mitte, entlang der Achse mit dem größeren Abstand. */
    public static int facingToCentre(int dx, int dz) {
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx > 0 ? 3 : 1;
        }
        return dz > 0 ? 0 : 2;
    }

    /** Größter erlaubter Abstand einer Bauplatz-Mitte zur Dorfmitte, wenn eine Mauer mit diesem Radius steht. */
    public static int centreLimitInsideWall(int wallRadius) {
        return wallRadius - WallPlan.TOWER_SIZE - HOUSE_REACH - 1;
    }
}
