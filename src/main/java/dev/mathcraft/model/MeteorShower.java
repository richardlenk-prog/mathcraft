package dev.mathcraft.model;

import java.util.random.RandomGenerator;

/**
 * Meteorschauer: Wie bei echten Einschlägen sind kleine Brocken häufig und große selten (Potenzgesetz).
 */
public final class MeteorShower {
    private MeteorShower() {
    }

    public static final int MAX_RADIUS = 4;
    public static final int MIN_DISTANCE = 24;
    public static final int MAX_DISTANCE = 72;

    /** Kraterradius 1 bis {@value #MAX_RADIUS}: Häufigkeit fällt etwa mit r^-2,5. */
    public static int radius(RandomGenerator rng) {
        double r = Math.pow(1.0 - rng.nextDouble(), -1.0 / 1.5);
        return (int) Math.min(MAX_RADIUS, r);
    }

    /** Anzahl der Einschläge eines Schauers: 3 bis 8. */
    public static int count(RandomGenerator rng) {
        return 3 + rng.nextInt(6);
    }

    /** Zufälliger Einschlagort als Versatz {dx, dz}, nie näher als {@value #MIN_DISTANCE} Blöcke am Spieler. */
    public static int[] offset(RandomGenerator rng) {
        double angle = rng.nextDouble() * Math.PI * 2;
        double dist = MIN_DISTANCE + 1 + rng.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE - 2);
        return new int[]{(int) Math.round(Math.cos(angle) * dist), (int) Math.round(Math.sin(angle) * dist)};
    }
}
