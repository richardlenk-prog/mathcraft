package dev.mathcraft.model;

/**
 * Flutwelle (Tsunami), die vom Meer ins Land läuft. Die Wasseroberfläche liegt an der Küste
 * {@code waveHeight} Blöcke über dem Meeresspiegel und sinkt landeinwärts exponentiell ab (Reibung).
 * Das Wasser dringt so weit vor, wie die Oberfläche über dem Gelände liegt; ein Hügel dazwischen
 * stoppt es. Die Front läuft in tiefem Wasser schneller als in flachem.
 */
public final class FloodWave {
    private FloodWave() {
    }

    /** Wasseroberfläche {@code i} Blöcke landeinwärts der Küste. */
    public static double surface(int i, double seaLevel, double waveHeight, double decayLength) {
        return seaLevel + waveHeight * Math.exp(-i / Math.max(1.0, decayLength));
    }

    /** Wassertiefe in ganzen Blöcken über dem Boden (0 = trocken). */
    public static int depthBlocks(double surface, double ground) {
        return (int) Math.max(0, Math.floor(surface - ground + 0.4));
    }

    /** Anzahl zusammenhängend überfluteter Zellen ab der Küste. {@code ground[i]} = Geländehöhe an Position i. */
    public static int reach(double[] ground, double seaLevel, double waveHeight, double decayLength) {
        int i = 0;
        while (i < ground.length && depthBlocks(surface(i, seaLevel, waveHeight, decayLength), ground[i]) >= 1) {
            i++;
        }
        return i;
    }

    /** Frontgeschwindigkeit in Blöcken pro Tick bei gegebener Wassertiefe. */
    public static double frontSpeed(double depth) {
        return Math.min(0.6, 0.2 + 0.12 * Math.sqrt(Math.max(0.0, depth)));
    }
}
