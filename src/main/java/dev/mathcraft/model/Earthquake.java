package dev.mathcraft.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Erdbeben nach echten Gesetzmäßigkeiten:
 * <ul>
 *   <li><b>Gutenberg-Richter:</b> Mit jeder Magnitudenstufe sind Beben etwa zehnmal seltener (b-Wert ≈ 1).</li>
 *   <li><b>Båth und Omori:</b> Nach einem starken Beben folgen Nachbeben, das größte etwa 1,2 Stufen schwächer,
 *       und ihre Häufigkeit nimmt mit der Zeit nach Omori ab (viele am Anfang, dann immer weniger).</li>
 * </ul>
 */
public final class Earthquake {
    private Earthquake() {
    }

    /** Magnitude aus einer auf [mMin, mMax] gekappten Gutenberg-Richter-Verteilung. */
    public static double sampleMagnitude(RandomGenerator rng, double mMin, double mMax, double b) {
        double c = 1.0 - Math.pow(10.0, -b * (mMax - mMin));
        double u = rng.nextDouble();
        return mMin - Math.log10(1.0 - u * c) / b;
    }

    public static String describe(double m) {
        if (m < 4.0) {
            return "kaum spürbar";
        }
        if (m < 5.0) {
            return "leicht";
        }
        if (m < 6.0) {
            return "mittel";
        }
        if (m < 7.0) {
            return "stark";
        }
        if (m < 8.0) {
            return "schwer";
        }
        return "verheerend";
    }

    /** Wirkradius in Blöcken. */
    public static int radius(double m) {
        return (int) Math.max(24, Math.min(128, 16 * m - 16));
    }

    public static boolean triggersAvalanches(double m) {
        return m >= 4.5;
    }

    public static boolean triggersTsunami(double m) {
        return m >= 6.5;
    }

    /** Wie viele Schneeschichten sich beim Beben lösen. */
    public static int avalancheGrains(double m) {
        return (int) Math.min(600, 40 * Math.pow(2, m - 4.5));
    }

    /** Höhe der Flutwelle an der Küste in Blöcken über dem Meeresspiegel. */
    public static double tsunamiWaveHeight(double m) {
        return 2.0 * Math.pow(2, m - 6.5);
    }

    public record Aftershock(int delayTicks, double magnitude) {
    }

    /** Nachbeben eines Hauptbebens (leer unter Magnitude 5), nach Zeit sortiert. */
    public static List<Aftershock> aftershocks(double main, RandomGenerator rng) {
        List<Aftershock> out = new ArrayList<>();
        if (main < 5.0) {
            return out;
        }
        int count = poisson(10.0, rng);
        double floor = main - 2.2;
        double ceiling = main - 1.0;
        double c0 = 60.0;
        double horizon = 2.0 * Season.TICKS_PER_DAY;
        double span = Math.log((horizon + c0) / c0);
        for (int i = 0; i < count; i++) {
            double t = c0 * (Math.exp(rng.nextDouble() * span) - 1.0);
            out.add(new Aftershock((int) Math.round(t), sampleMagnitude(rng, floor, ceiling, 1.0)));
        }
        out.sort(Comparator.comparingInt(Aftershock::delayTicks));
        return out;
    }

    static int poisson(double lambda, RandomGenerator rng) {
        double limit = Math.exp(-lambda);
        double p = 1.0;
        int k = 0;
        do {
            k++;
            p *= rng.nextDouble();
        } while (p > limit);
        return k - 1;
    }
}
