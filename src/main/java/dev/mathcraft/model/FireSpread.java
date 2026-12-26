package dev.mathcraft.model;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Waldbrand als Zellautomat (Forest-Fire-Modell). Jede brennende Zelle versucht pro Schritt, ihre acht
 * Nachbarn zu entzünden. Die Wahrscheinlichkeit wächst mit Trockenheit und ist in Windrichtung am größten
 * (exponentieller Windfaktor), gegen den Wind am kleinsten. So entsteht die typische eiförmige Brandfläche.
 */
public final class FireSpread {
    private FireSpread() {
    }

    /** Ob an dieser Stelle noch unverbrannter Brennstoff liegt. */
    public interface Field {
        boolean flammable(int x, int z);
    }

    public record Cell(int x, int z) {
    }

    private static final int[][] NEIGHBOURS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };
    private static final double WIND_K = 1.1;

    /** Trockenheit 0..1 je nach Jahreszeit; Regen löscht fast alles. */
    public static double dryness(Season season, boolean raining) {
        double base = switch (season) {
            case SUMMER -> 1.0;
            case AUTUMN -> 0.6;
            case SPRING -> 0.3;
            case WINTER -> 0.0;
        };
        return raining ? base * 0.2 : base;
    }

    public static double ignitionProbability(double base, double dryness, double windX, double windZ,
                                             double windStrength, int dx, int dz) {
        double len = Math.hypot(dx, dz);
        double cos = (dx * windX + dz * windZ) / len;
        double wind = Math.exp(WIND_K * windStrength * cos);
        double distance = len > 1.0 ? 0.7 : 1.0;
        return Math.max(0.0, Math.min(1.0, base * dryness * wind * distance));
    }

    /** Die Nachbarn der brennenden Zelle (x, z), die in diesem Schritt Feuer fangen. */
    public static List<Cell> spread(Field f, int x, int z, double base, double dryness,
                                    double windX, double windZ, double windStrength, RandomGenerator rng) {
        List<Cell> ignited = new ArrayList<>();
        for (int[] d : NEIGHBOURS) {
            int tx = x + d[0];
            int tz = z + d[1];
            if (!f.flammable(tx, tz)) {
                continue;
            }
            double p = ignitionProbability(base, dryness, windX, windZ, windStrength, d[0], d[1]);
            if (rng.nextDouble() < p) {
                ignited.add(new Cell(tx, tz));
            }
        }
        return ignited;
    }
}
