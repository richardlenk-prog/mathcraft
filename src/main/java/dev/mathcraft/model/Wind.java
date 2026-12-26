package dev.mathcraft.model;

import java.util.Random;

/**
 * Ein langsam driftender Wind: Richtung und Stärke sind Summen von Sinuswellen
 * mit verschiedenen Perioden (Stunden bis Tage Spielzeit). Deterministisch pro Seed.
 */
public final class Wind {

    /** Windrichtung als Einheitsvektor in der Weltebene (x = Osten, z = Süden), Stärke 0..1. */
    public record State(double dirX, double dirZ, double strength) {
        private static final String[] COMPASS = {
                "Osten", "Südosten", "Süden", "Südwesten", "Westen", "Nordwesten", "Norden", "Nordosten"
        };

        /** Himmelsrichtung, in die der Wind weht. */
        public String compass() {
            double angle = Math.atan2(dirZ, dirX);
            int idx = Math.floorMod(Math.round(angle / (Math.PI / 4)), 8);
            return COMPASS[idx];
        }
    }

    private static final double TWO_PI = Math.PI * 2;

    private final double base;
    private final double p1, p2, p3;
    private final double f1, f2, f3;

    public Wind(long seed) {
        Random r = new Random(seed);
        base = r.nextDouble() * TWO_PI;
        p1 = Season.TICKS_PER_DAY * (2.5 + r.nextDouble());
        p2 = Season.TICKS_PER_DAY * (0.6 + 0.4 * r.nextDouble());
        p3 = Season.TICKS_PER_DAY * (1.5 + r.nextDouble());
        f1 = r.nextDouble() * TWO_PI;
        f2 = r.nextDouble() * TWO_PI;
        f3 = r.nextDouble() * TWO_PI;
    }

    /**
     * Wind für das Klima: eine feste Hauptwindrichtung (pro Seed) mit den Schwankungen des Wetters obendrauf.
     * Die Richtung weicht höchstens etwa 30 Grad von der Hauptrichtung ab, damit Regenseite und Regenschatten
     * eines Berges beständig bleiben und das Land sich dauerhaft verändern kann.
     */
    public State climate(long tick) {
        State now = at(tick);
        double x = Math.cos(base) + 0.5 * now.dirX();
        double z = Math.sin(base) + 0.5 * now.dirZ();
        double len = Math.hypot(x, z);
        return new State(x / len, z / len, now.strength());
    }

    public State at(long tick) {
        double t = tick;
        double angle = base
                + 1.3 * Math.sin(TWO_PI * t / p1 + f1)
                + 0.5 * Math.sin(TWO_PI * t / p2 + f2);
        double strength = 0.55
                + 0.35 * Math.sin(TWO_PI * t / p3 + f3)
                + 0.10 * Math.sin(TWO_PI * t / (p2 * 0.37) + f1);
        strength = Math.max(0.05, Math.min(1.0, strength));
        return new State(Math.cos(angle), Math.sin(angle), strength);
    }
}
