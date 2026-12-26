package dev.mathcraft.model;

/**
 * Feuchtigkeit und Regen über Gelände, mit Regenschatten hinter Bergen. Reine Mathematik, kennt kein Minecraft.
 *
 * <p>Das Land wird in Zellen eingeteilt. Der Wind trägt ein Luftpaket Zelle für Zelle windabwärts:
 * <ul>
 *   <li>Über Wasser nimmt die Luft Feuchtigkeit auf, über Land langsam wieder (bis zu einem Gleichgewicht).</li>
 *   <li><b>Regen am Hang:</b> Steigt das Gelände höher als je zuvor auf dem bisherigen Weg der Luft
 *       ("Sättigungshöhe"), regnet ein Teil der Feuchtigkeit ab. Je steiler, desto mehr.</li>
 *   <li>Absinkende Luft regnet nicht mehr; die Sättigungshöhe sinkt nur langsam, deshalb
 *       lösen kleine Unebenheiten hinter einem Berg keinen Regen aus.</li>
 * </ul>
 * Hinter einem hohen Berg kommt deshalb kaum noch Feuchtigkeit an (Regenschatten), vor ihm staut sie sich ab.
 * Es wird nie Wasser erzeugt: Feuchtigkeit am Anfang plus Verdunstung ergibt Regen plus Restfeuchte.
 */
public final class Climate {
    private Climate() {
    }

    public enum Zone { DRY, NEUTRAL, WET }

    /** Das Gelände in Zellen. i und j laufen von 0 bis n-1; Höhen in Blöcken. */
    public interface Terrain {
        /** false, wenn dieser Teil der Welt nicht geladen ist (dann wird er einfach durchlaufen). */
        boolean known(int i, int j);

        double height(int i, int j);

        boolean water(int i, int j);
    }

    public record Params(double baseline, double landEquilibrium, double landRecharge, double waterEvaporation,
                         double orographicK, double baseRain, double descent, double dryHumidity, double wetRain,
                         double liftThreshold) {
        public static Params defaults() {
            return new Params(0.5, 0.5, 0.02, 0.3, 0.04, 0.008, 1.0, 0.2, 0.04, 1.0);
        }
    }

    /** Ergebnis für alle Zellen. Feuchte und Regen pro Zelle, Wolkendichte von 0 bis 1. */
    public static final class Field {
        public final int n;
        public final double[][] humidity;
        public final double[][] rain;
        public final double[][] cloud;
        public final double[][] evaporation;
        private final boolean[][] land;
        private final Params params;

        Field(int n, Params params) {
            this.n = n;
            this.params = params;
            this.humidity = new double[n][n];
            this.rain = new double[n][n];
            this.cloud = new double[n][n];
            this.evaporation = new double[n][n];
            this.land = new boolean[n][n];
        }

        public boolean inRange(int i, int j) {
            return i >= 0 && j >= 0 && i < n && j < n;
        }

        public Zone zone(int i, int j) {
            if (!inRange(i, j) || !land[i][j]) {
                return Zone.NEUTRAL;
            }
            if (rain[i][j] >= params.wetRain()) {
                return Zone.WET;
            }
            if (humidity[i][j] <= params.dryHumidity()) {
                return Zone.DRY;
            }
            return Zone.NEUTRAL;
        }
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    /**
     * @param dirX     Windrichtung (Einheitsvektor, +x = Osten)
     * @param dirZ     Windrichtung (+z = Süden)
     * @param strength Windstärke 0..1; stärkerer Wind drückt die Luft kräftiger nach oben (mehr Regen am Hang)
     */
    public static Field compute(Terrain t, int n, double dirX, double dirZ, double strength, Params p) {
        Field f = new Field(n, p);
        int sx = (int) Math.round(dirX);
        int sz = (int) Math.round(dirZ);
        if (sx == 0 && sz == 0) {
            sx = 1;
        }
        double[][] sat = new double[n][n];
        double kEff = p.orographicK() * (0.5 + clamp01(strength));

        int iStart = sx >= 0 ? 0 : n - 1;
        int iStep = sx >= 0 ? 1 : -1;
        int jStart = sz >= 0 ? 0 : n - 1;
        int jStep = sz >= 0 ? 1 : -1;

        for (int a = 0, i = iStart; a < n; a++, i += iStep) {
            for (int b = 0, j = jStart; b < n; b++, j += jStep) {
                int ui = i - sx;
                int uj = j - sz;
                boolean hasUp = ui >= 0 && ui < n && uj >= 0 && uj < n;
                double qUp = hasUp ? f.humidity[ui][uj] : p.baseline();
                double aUp = hasUp ? sat[ui][uj] : Double.NaN;

                if (!t.known(i, j)) {
                    // Nicht geladen: Luft zieht unverändert durch.
                    f.humidity[i][j] = qUp;
                    sat[i][j] = aUp;
                    f.cloud[i][j] = clamp01(1.2 * (qUp - 0.2));
                    continue;
                }

                boolean water = t.water(i, j);
                double h = t.height(i, j);
                if (Double.isNaN(aUp)) {
                    aUp = h;
                }
                f.land[i][j] = !water;

                double evap = water
                        ? (1.0 - qUp) * p.waterEvaporation()
                        : Math.max(0.0, (p.landEquilibrium() - qUp) * p.landRecharge());
                double q = qUp + evap;
                double qBefore = q;

                double lift = Math.max(0.0, h - aUp - p.liftThreshold());
                double orographic = q * (1.0 - Math.exp(-kEff * lift));
                q -= orographic;
                double background = q * p.baseRain();
                q -= background;
                double rain = orographic + background;

                sat[i][j] = Math.max(h, aUp - p.descent());
                f.humidity[i][j] = q;
                f.rain[i][j] = rain;
                f.evaporation[i][j] = evap;
                f.cloud[i][j] = clamp01(1.2 * (qBefore - 0.2) + 4.0 * rain);
            }
        }
        return f;
    }
}
