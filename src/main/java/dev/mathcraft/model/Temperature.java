package dev.mathcraft.model;

/** Wie warm es sich anfühlt und wie der Körper darauf reagiert. Reine Mathematik, kennt kein Minecraft. */
public final class Temperature {
    private Temperature() {
    }

    public static final double COLD_BELOW = 2;
    public static final double HOT_ABOVE = 32;
    /** Ab diesem Wert spürt man die Folgen. */
    public static final int FEEL = 40;
    /** Ab diesem Wert wird es gefährlich. */
    public static final int DANGER = 90;

    /**
     * @param biomeTemp Temperatur des Bioms im Spiel (Schneeland 0, Ebene 0.8, Wüste 2.0)
     * @param heat      Wärme aus der Nähe (Feuer, Lava, Ofen) in Grad, negativ für Eis
     * @param leather   Zahl der getragenen Lederteile
     * @param metal     Zahl der getragenen Rüstungsteile aus Metall oder Diamant
     */
    public record Surroundings(double biomeTemp, Season season, boolean night, int y, boolean rain,
                               boolean sheltered, boolean underground, boolean inWater, double heat,
                               int leather, int metal) {
    }

    /** Gefühlte Temperatur in Grad. */
    public static double felt(Surroundings s) {
        double t;
        if (s.underground()) {
            t = 12;
        } else {
            double b = s.biomeTemp();
            t = b <= 0.8 ? 25 * b : 20 + (b - 0.8) * 15;
            if (s.season() != null) {
                t += switch (s.season()) {
                    case SPRING -> 0;
                    case SUMMER -> 7;
                    case AUTUMN -> -2;
                    case WINTER -> -12;
                };
            }
            if (s.night()) {
                // In der Wüste wird es nachts richtig kalt.
                t -= b > 1.5 ? 24 : 6;
            }
            t -= Math.max(0, s.y() - 90) * 0.12;
            if (s.rain()) {
                t -= 4;
            }
            if (s.sheltered()) {
                t += (18 - t) * 0.5;
            }
        }
        t += Math.max(-10, Math.min(30, s.heat()));
        t += s.leather() * 3.5;
        // Volle Rüstung in der Hitze macht es schlimmer.
        if (t > 24) {
            t += s.metal() * 1.5;
        }
        // Wasser kühlt immer so weit, dass man sich von der Hitze erholt.
        if (s.inWater()) {
            t = Math.min(t - 10, 24);
        }
        return t;
    }

    /**
     * Der Körper kühlt aus oder heizt sich auf, erholt sich aber schnell, sobald es angenehm ist.
     * Eine Sekunde weiter: -100 (erfroren) über 0 (wohl) bis 100 (Hitzschlag).
     */
    public static int step(int body, double felt) {
        if (felt < COLD_BELOW) {
            int rate = felt < -10 ? 4 : 2;
            return Math.max(-100, Math.min(body, 0) - rate);
        }
        if (felt > HOT_ABOVE) {
            int rate = felt > 42 ? 4 : 2;
            return Math.min(100, Math.max(body, 0) + rate);
        }
        return body > 0 ? Math.max(0, body - 8) : Math.min(0, body + 8);
    }
}
