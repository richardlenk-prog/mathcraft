package dev.mathcraft.model;

/**
 * Niederschlag: Wo fällt Schnee, wo Regen, und wie stark? Reine Entscheidungsregeln, kennt kein Minecraft.
 *
 * <ul>
 *   <li><b>Stärke:</b> Regen aus Stau am Hang ({@code 6 * Regenmenge} des {@link Climate}-Modells), im Winter kommt
 *       flächendeckender Schneefall dazu, der mit der Luftfeuchte wächst. Hinter hohen Bergen ist die Luft trocken, dort
 *       fällt nichts.</li>
 *   <li><b>Schnee oder Regen:</b> ab der Schneegrenze fällt Schnee, darunter Regen. Im Winter liegt die Schneegrenze
 *       ganz unten, im Sommer nur auf den höchsten Gipfeln.</li>
 * </ul>
 */
public final class Precipitation {
    private Precipitation() {
    }

    public enum Kind { NONE, RAIN, SNOW }

    public record Result(Kind kind, double intensity) {
    }

    /** Unter dieser Stärke fällt praktisch nichts. */
    public static final double MIN_INTENSITY = 0.15;

    /** Höhe (y), ab der Niederschlag als Schnee fällt. Im Winter überall. */
    public static int snowline(Season s) {
        return switch (s) {
            case WINTER -> -64;
            case SPRING -> 130;
            case AUTUMN -> 110;
            case SUMMER -> 190;
        };
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    /**
     * @param humidity Feuchte der Luft in der Zelle nach dem Abregnen (0..1)
     * @param rain     abgeregnete Menge in der Zelle
     */
    public static double intensity(Season s, double humidity, double rain) {
        double orographic = 6.0 * rain;
        double frontal = 0.0;
        if (s == Season.WINTER) {
            frontal = 0.5 * clamp01((humidity - 0.1) / 0.3);
        }
        return clamp01(frontal + orographic);
    }

    public static Kind kind(Season s, double y, double intensity) {
        if (intensity < MIN_INTENSITY) {
            return Kind.NONE;
        }
        return y >= snowline(s) ? Kind.SNOW : Kind.RAIN;
    }

    public static Result at(Season s, double y, double humidity, double rain) {
        double i = intensity(s, humidity, rain);
        return new Result(kind(s, y, i), i);
    }
}
