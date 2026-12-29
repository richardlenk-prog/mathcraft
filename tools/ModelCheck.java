import dev.mathcraft.model.Temperature;
import dev.mathcraft.model.Climate;
import dev.mathcraft.model.DuneModel;
import dev.mathcraft.model.Earthquake;
import dev.mathcraft.model.Landscape;
import dev.mathcraft.model.Precipitation;
import dev.mathcraft.model.FireSpread;
import dev.mathcraft.model.FloodWave;
import dev.mathcraft.model.HamletPlan;
import dev.mathcraft.model.HamletRegistry;
import dev.mathcraft.model.SnowSlide;
import dev.mathcraft.model.HouseBlueprint;
import dev.mathcraft.model.Season;
import dev.mathcraft.model.TraderMarket;
import dev.mathcraft.model.VillageGrowth;
import dev.mathcraft.model.VillageLayout;
import dev.mathcraft.model.VillageRegistry;
import dev.mathcraft.model.WallPlan;
import dev.mathcraft.model.Wind;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Selbsttest der reinen Rechenlogik (ohne Minecraft). Aufruf siehe README:
 *   javac -d out src/main/java/dev/mathcraft/model/*.java tools/ModelCheck.java
 *   java -cp out ModelCheck
 */
public class ModelCheck {
    static int failures = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok    " : "  FEHLER ") + what);
        if (!ok) {
            failures++;
        }
    }

    public static void main(String[] args) {
        temperature();
        seasons();
        wind();
        dunes();
        earthquakes();
        avalanches();
        floodWave();
        wildfire();
        climate();
        landscape();
        precipitation();
        villageGrowth();
        villageLayout();
        houseBlueprint();
        wallPlan();
        traderMarket();
        meteorShower();
        wallDecorations();
        villageRegistry();
        hamlets();
        System.out.println(failures == 0 ? "\nAlles in Ordnung." : "\n" + failures + " Prüfung(en) fehlgeschlagen.");
        System.exit(failures == 0 ? 0 : 1);
    }

    static void seasons() {
        System.out.println("Jahreszeiten");
        long d = Season.TICKS_PER_DAY;
        Season.Position p = Season.at(0, 8);
        check(p.season() == Season.SPRING && p.dayInSeason() == 1 && p.year() == 1, "Tag 0 = Frühling, Tag 1, Jahr 1");
        p = Season.at(7 * d + 5, 8);
        check(p.season() == Season.SPRING && p.dayInSeason() == 8, "Tag 7 = letzter Frühlingstag");
        p = Season.at(8 * d, 8);
        check(p.season() == Season.SUMMER && p.dayInSeason() == 1, "Tag 8 = Sommer beginnt");
        p = Season.at(24 * d, 8);
        check(p.season() == Season.WINTER && p.dayInSeason() == 1, "Tag 24 = Winter beginnt");
        p = Season.at(32 * d, 8);
        check(p.season() == Season.SPRING && p.year() == 2, "Tag 32 = Frühling im Jahr 2");
        check(Season.at(-5, 8).season() == Season.SPRING, "negative Zeit crasht nicht");
    }

    static void wind() {
        System.out.println("Wind");
        Wind w = new Wind(42);
        boolean unit = true;
        boolean range = true;
        double maxStep = 0;
        double minS = 9, maxS = -9;
        Wind.State prev = w.at(0);
        for (long t = 1; t < 24000L * 20; t += 20) {
            Wind.State s = w.at(t);
            double len = Math.hypot(s.dirX(), s.dirZ());
            unit &= Math.abs(len - 1.0) < 1e-9;
            range &= s.strength() >= 0.05 && s.strength() <= 1.0;
            minS = Math.min(minS, s.strength());
            maxS = Math.max(maxS, s.strength());
            double dot = prev.dirX() * s.dirX() + prev.dirZ() * s.dirZ();
            maxStep = Math.max(maxStep, Math.acos(Math.min(1, dot)));
            prev = s;
        }
        check(unit, "Richtung ist immer ein Einheitsvektor");
        check(range, "Stärke bleibt zwischen 0,05 und 1");
        check(maxS - minS > 0.4, String.format("Stärke schwankt (%.2f bis %.2f)", minS, maxS));
        check(maxStep < 0.02, String.format("Richtung ändert sich langsam (max %.4f rad pro 20 Ticks)", maxStep));
        check(new Wind(1).at(5000).dirX() != new Wind(2).at(5000).dirX(), "andere Seeds geben anderen Wind");
        Wind.State east = new Wind.State(1, 0, 1);
        Wind.State south = new Wind.State(0, 1, 1);
        Wind.State west = new Wind.State(-1, 0, 1);
        check(east.compass().equals("Osten") && south.compass().equals("Süden") && west.compass().equals("Westen"),
                "Kompass: +x = Osten, +z = Süden, -x = Westen");
    }

    /** Torus-Welt: Ränder laufen um, damit nichts verloren geht. */
    static final class Torus implements DuneModel.Field {
        final int n;
        final int base;
        final int[][] h;

        Torus(int n, int base) {
            this.n = n;
            this.base = base;
            this.h = new int[n][n];
            for (int[] row : h) {
                java.util.Arrays.fill(row, base);
            }
        }

        int w(int v) {
            return Math.floorMod(v, n);
        }

        @Override
        public int height(int x, int z) {
            return h[w(x)][w(z)];
        }

        @Override
        public boolean isSand(int x, int z) {
            return height(x, z) > base;
        }

        void apply(DuneModel.Move m) {
            h[w(m.fromX())][w(m.fromZ())]--;
            h[w(m.toX())][w(m.toZ())]++;
        }

        long mass() {
            long s = 0;
            for (int[] row : h) {
                for (int v : row) {
                    s += v - base;
                }
            }
            return s;
        }

        int minHeight() {
            int m = Integer.MAX_VALUE;
            for (int[] row : h) {
                for (int v : row) {
                    m = Math.min(m, v);
                }
            }
            return m;
        }

        /** Mittelpunkt der Masse in x, als Kreismittel (Torus). */
        double centreX() {
            double sx = 0, sy = 0;
            for (int x = 0; x < n; x++) {
                for (int z = 0; z < n; z++) {
                    double wgt = h[x][z] - base;
                    double a = 2 * Math.PI * x / n;
                    sx += wgt * Math.cos(a);
                    sy += wgt * Math.sin(a);
                }
            }
            return Math.atan2(sy, sx) / (2 * Math.PI) * n;
        }
    }

    static void settle(DuneModel model, Torus f, int x, int z) {
        for (int i = 0; i < 6; i++) {
            Optional<DuneModel.Move> r = model.relax(f, x, z);
            if (r.isEmpty()) {
                return;
            }
            f.apply(r.get());
            x = r.get().toX();
            z = r.get().toZ();
        }
    }

    /** Lässt eine Sandhaufen-Welt wehen und gibt die Verschiebung des Schwerpunkts in x zurück. */
    static double blow(double dirX, double dirZ, int picks, long seed, Torus out) {
        DuneModel model = DuneModel.defaults();
        SplittableRandom rng = new SplittableRandom(seed);
        int n = out.n;
        for (int x = 0; x < n; x++) {
            for (int z = 0; z < n; z++) {
                double dist = Math.hypot(x - 16, z - 32);
                out.h[x][z] = out.base + (int) Math.max(0, Math.round(6 - dist));
            }
        }
        double before = out.centreX();
        for (int i = 0; i < picks; i++) {
            int x = rng.nextInt(n);
            int z = rng.nextInt(n);
            Optional<DuneModel.Move> m = model.saltate(out, x, z, dirX, dirZ, rng);
            if (m.isPresent()) {
                out.apply(m.get());
                settle(model, out, m.get().toX(), m.get().toZ());
                settle(model, out, m.get().fromX(), m.get().fromZ());
            }
        }
        double shift = out.centreX() - before;
        if (shift > out.n / 2.0) {
            shift -= out.n;
        }
        if (shift < -out.n / 2.0) {
            shift += out.n;
        }
        return shift;
    }

    static void dunes() {
        System.out.println("Dünen");
        Torus a = new Torus(64, 10);
        long massBefore;
        {
            Torus probe = new Torus(64, 10);
            blow(1, 0, 0, 1, probe);
            massBefore = probe.mass();
        }
        double east = blow(1, 0, 20000, 7, a);
        check(a.mass() == massBefore, "Masse bleibt erhalten (" + massBefore + " Blöcke)");
        check(a.minHeight() >= 10, "nirgends tiefer als der Grund");
        check(east > 1.0, String.format("Wind nach Osten: Haufen wandert nach Osten (%.1f Blöcke)", east));

        Torus b = new Torus(64, 10);
        double west = blow(-1, 0, 20000, 7, b);
        check(west < -1.0, String.format("Wind nach Westen: Haufen wandert nach Westen (%.1f Blöcke)", west));

        Torus c = new Torus(64, 10);
        double diag = blow(Math.sqrt(0.5), Math.sqrt(0.5), 20000, 11, c);
        check(diag > 0.5, String.format("Wind nach Südosten: Schwerpunkt wandert in +x (%.1f Blöcke)", diag));

        // Lawinen: ein Zacken muss in sich zusammenfallen und es darf dabei nichts verloren gehen.
        Torus s = new Torus(16, 10);
        s.h[8][8] = 10 + 12;
        long m0 = s.mass();
        DuneModel model = DuneModel.defaults();
        boolean converged = false;
        for (int round = 0; round < 100000 && !converged; round++) {
            converged = true;
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    Optional<DuneModel.Move> r = model.relax(s, x, z);
                    if (r.isPresent()) {
                        s.apply(r.get());
                        converged = false;
                    }
                }
            }
        }
        int maxDiff = 0;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int[][] d = {{1, 0}, {0, 1}};
                for (int[] dd : d) {
                    maxDiff = Math.max(maxDiff, Math.abs(s.height(x, z) - s.height(x + dd[0], z + dd[1])));
                }
            }
        }
        check(converged, "Lawine kommt zur Ruhe");
        check(s.mass() == m0, "Lawine erhält die Masse");
        check(maxDiff <= 2, "danach ist kein Hang steiler als 2 Blöcke (max " + maxDiff + ")");
    }

    static void earthquakes() {
        System.out.println("Erdbeben");
        SplittableRandom rng = new SplittableRandom(99);
        int n = 200_000;
        double sum = 0;
        double min = 99, max = 0;
        int atLeast4 = 0, atLeast5 = 0;
        for (int i = 0; i < n; i++) {
            double m = Earthquake.sampleMagnitude(rng, 3.0, 8.0, 1.0);
            sum += m;
            min = Math.min(min, m);
            max = Math.max(max, m);
            if (m >= 4.0) {
                atLeast4++;
            }
            if (m >= 5.0) {
                atLeast5++;
            }
        }
        double bEstimate = Math.log10(Math.E) / (sum / n - 3.0);
        check(min >= 3.0 && max <= 8.0, String.format("Magnituden bleiben in [3, 8] (%.2f bis %.2f)", min, max));
        check(Math.abs(bEstimate - 1.0) < 0.03, String.format("Gutenberg-Richter b-Wert ≈ 1 (geschätzt %.3f)", bEstimate));
        check(Math.abs(atLeast4 / (double) n - 0.10) < 0.01, String.format("jede Stufe etwa 10x seltener: M>=4 sind %.1f %%", 100.0 * atLeast4 / n));
        check(Math.abs(atLeast5 / (double) n - 0.01) < 0.003, String.format("M>=5 sind %.2f %%", 100.0 * atLeast5 / n));

        check(Earthquake.aftershocks(4.9, rng).isEmpty(), "unter M5 gibt es keine Nachbeben");
        int runs = 2000;
        long total = 0;
        int early = 0;
        boolean magsOk = true;
        boolean sorted = true;
        boolean inRange = true;
        for (int i = 0; i < runs; i++) {
            java.util.List<Earthquake.Aftershock> list = Earthquake.aftershocks(6.5, rng);
            total += list.size();
            int prev = -1;
            for (Earthquake.Aftershock a : list) {
                magsOk &= a.magnitude() >= 4.3 - 1e-9 && a.magnitude() <= 5.5 + 1e-9;
                sorted &= a.delayTicks() >= prev;
                prev = a.delayTicks();
                inRange &= a.delayTicks() >= 0 && a.delayTicks() <= 2 * 24000 + 1;
                if (a.delayTicks() < 4800) {
                    early++;
                }
            }
        }
        double mean = total / (double) runs;
        check(Math.abs(mean - 10.0) < 0.5, String.format("im Mittel etwa 10 Nachbeben (%.2f)", mean));
        check(magsOk, "Nachbeben sind schwächer als das Hauptbeben (M4,3 bis 5,5 bei M6,5)");
        check(sorted && inRange, "Nachbeben sind nach Zeit sortiert und liegen in den nächsten 2 Tagen");
        check(early / (double) total > 0.5, String.format("Omori: über die Hälfte kommt in den ersten 4 Minuten (%.0f %%)", 100.0 * early / total));
        check(Earthquake.describe(4.5).equals("leicht") && Earthquake.describe(8.2).equals("verheerend"), "Beschreibung nach Stärke");
        check(Earthquake.avalancheGrains(6.5) > Earthquake.avalancheGrains(5.5) && Earthquake.tsunamiWaveHeight(7.5) > Earthquake.tsunamiWaveHeight(6.5),
                "stärkere Beben lösen mehr Schnee und höhere Wellen aus");
    }

    /** Berghang aus Höhen- und Schneefeld. */
    static final class Slope implements SnowSlide.Field {
        final int w, h;
        final int[][] ground, snow;

        Slope(int w, int h) {
            this.w = w;
            this.h = h;
            this.ground = new int[w][h];
            this.snow = new int[w][h];
        }

        boolean in(int x, int z) {
            return x >= 0 && z >= 0 && x < w && z < h;
        }

        @Override
        public int ground(int x, int z) {
            return in(x, z) ? ground[x][z] : 0;
        }

        @Override
        public int snow(int x, int z) {
            return in(x, z) ? snow[x][z] : -1;
        }

        void apply(SnowSlide.Move m) {
            snow[m.fromX()][m.fromZ()]--;
            snow[m.toX()][m.toZ()]++;
        }

        long mass() {
            long s = 0;
            for (int[] row : snow) {
                for (int v : row) {
                    s += v;
                }
            }
            return s;
        }

        double meanX() {
            double sx = 0;
            double s = 0;
            for (int x = 0; x < w; x++) {
                for (int z = 0; z < h; z++) {
                    sx += (double) x * snow[x][z];
                    s += snow[x][z];
                }
            }
            return sx / s;
        }
    }

    static void avalanches() {
        System.out.println("Lawinen");
        SnowSlide model = SnowSlide.defaults();
        SplittableRandom rng = new SplittableRandom(5);

        Slope s = new Slope(70, 40);
        for (int x = 0; x < 70; x++) {
            for (int z = 0; z < 40; z++) {
                s.ground[x][z] = Math.max(0, 40 - x);
                s.snow[x][z] = x < 40 ? 4 : 0;
            }
        }
        long mass0 = s.mass();
        double mean0 = s.meanX();
        int moves = 0;
        for (int i = 0; i < 30000; i++) {
            Optional<SnowSlide.Move> m = model.slideOne(s, rng.nextInt(40), rng.nextInt(40), rng);
            if (m.isPresent()) {
                s.apply(m.get());
                moves++;
            }
        }
        int max = 0, min = 99;
        for (int[] row : s.snow) {
            for (int v : row) {
                max = Math.max(max, v);
                min = Math.min(min, v);
            }
        }
        long apron = 0;
        for (int x = 40; x < 70; x++) {
            for (int z = 0; z < 40; z++) {
                apron += s.snow[x][z];
            }
        }
        check(s.mass() == mass0, "Schnee bleibt erhalten (" + mass0 + " Schichten)");
        check(min >= 0 && max <= 6, "nirgends negativ und nie mehr als 6 Schichten (max " + max + ")");
        check(moves > 1000, "am Hang gehen Lawinen ab (" + moves + " Rutschungen)");
        check(s.meanX() > mean0 + 1.5, String.format("der Schnee wandert bergab (Schwerpunkt %.1f -> %.1f)", mean0, s.meanX()));
        check(apron > 0, "am Hangfuß sammelt sich Schnee (" + apron + " Schichten)");

        Slope flat = new Slope(20, 20);
        for (int x = 0; x < 20; x++) {
            for (int z = 0; z < 20; z++) {
                flat.ground[x][z] = 50;
                flat.snow[x][z] = 3;
            }
        }
        int flatMoves = 0;
        for (int i = 0; i < 2000; i++) {
            if (model.slideOne(flat, rng.nextInt(20), rng.nextInt(20), rng).isPresent()) {
                flatMoves++;
            }
        }
        check(flatMoves == 0, "auf ebenem Boden rutscht nichts");
        Slope fresh = new Slope(70, 40);
        for (int x = 0; x < 70; x++) {
            for (int z = 0; z < 40; z++) {
                fresh.ground[x][z] = Math.max(0, 40 - x);
                fresh.snow[x][z] = x < 40 ? 4 : 0;
            }
        }
        check(!model.isLoaded(flat, 10, 10, 3) && model.isLoaded(fresh, 10, 10, 3), "beladener Steilhang ist lawinenreif, Ebene nicht");
    }

    static void floodWave() {
        System.out.println("Flutwelle");
        double[] ramp = new double[100];
        for (int i = 0; i < ramp.length; i++) {
            ramp[i] = 63 + 0.25 * i;
        }
        int r2 = FloodWave.reach(ramp, 63, 2.0, 30);
        int r5 = FloodWave.reach(ramp, 63, 5.0, 30);
        int r8 = FloodWave.reach(ramp, 63, 8.0, 30);
        check(r2 > 0 && r5 > r2 && r8 > r5, "höhere Welle dringt weiter ein (" + r2 + " < " + r5 + " < " + r8 + " Blöcke)");
        check(FloodWave.reach(ramp, 63, 0.0, 30) == 0, "ohne Welle bleibt das Land trocken");

        double[] plain = new double[100];
        java.util.Arrays.fill(plain, 63);
        double[] ridge = plain.clone();
        ridge[10] = 80;
        check(FloodWave.reach(plain, 63, 5.0, 30) > 30, "flache Küstenebene wird weit überflutet (" + FloodWave.reach(plain, 63, 5.0, 30) + " Blöcke)");
        check(FloodWave.reach(ridge, 63, 5.0, 30) <= 10, "ein Hügel stoppt die Welle (" + FloodWave.reach(ridge, 63, 5.0, 30) + " Blöcke)");

        boolean decreasing = true;
        int prev = Integer.MAX_VALUE;
        for (int i = 0; i < 60; i++) {
            int d = FloodWave.depthBlocks(FloodWave.surface(i, 63, 5.0, 30), 63);
            decreasing &= d <= prev;
            prev = d;
        }
        check(decreasing, "Wassertiefe nimmt landeinwärts ab");
        check(FloodWave.frontSpeed(4) > FloodWave.frontSpeed(1) && FloodWave.frontSpeed(100) <= 0.6, "Front ist in tiefem Wasser schneller, aber begrenzt");
    }

    /** Waldstück, in dem jede Zelle brennbar ist, bis sie Feuer fängt. */
    static double[] burn(long seed, double wx, double wz, double ws, double dryness) {
        int n = 81;
        boolean[][] fuel = new boolean[n][n];
        for (boolean[] row : fuel) {
            java.util.Arrays.fill(row, true);
        }
        FireSpread.Field field = (x, z) -> x >= 0 && z >= 0 && x < n && z < n && fuel[x][z];
        SplittableRandom rng = new SplittableRandom(seed);
        java.util.List<int[]> active = new java.util.ArrayList<>();
        fuel[40][40] = false;
        active.add(new int[]{40, 40, 3});
        int count = 1;
        int minX = 40, maxX = 40;
        // Nur 12 Schritte: so wird die Ausbreitungsgeschwindigkeit verglichen, bevor das Feuer den Rand erreicht.
        for (int step = 0; step < 12 && !active.isEmpty(); step++) {
            java.util.List<int[]> next = new java.util.ArrayList<>();
            for (int[] a : active) {
                for (FireSpread.Cell c : FireSpread.spread(field, a[0], a[1], 0.2, dryness, wx, wz, ws, rng)) {
                    if (fuel[c.x()][c.z()]) {
                        fuel[c.x()][c.z()] = false;
                        next.add(new int[]{c.x(), c.z(), 3});
                        count++;
                        minX = Math.min(minX, c.x());
                        maxX = Math.max(maxX, c.x());
                    }
                }
                if (--a[2] > 0) {
                    next.add(a);
                }
            }
            active = next;
        }
        return new double[]{count, 40 - minX, maxX - 40};
    }

    static void wildfire() {
        System.out.println("Waldbrand");
        int runs = 30;
        double eastWind = 0, westWind = 0, eastCalm = 0, westCalm = 0;
        for (int i = 0; i < runs; i++) {
            double[] windy = burn(1000 + i, 1, 0, 0.9, 1.0);
            double[] calm = burn(2000 + i, 1, 0, 0.0, 1.0);
            eastWind += windy[2];
            westWind += windy[1];
            eastCalm += calm[2];
            westCalm += calm[1];
        }
        eastWind /= runs;
        westWind /= runs;
        eastCalm /= runs;
        westCalm /= runs;
        check(eastWind > westWind + 3, String.format("Wind nach Osten: Feuer läuft weiter nach Osten (%.1f) als nach Westen (%.1f)", eastWind, westWind));
        check(Math.abs(eastCalm - westCalm) < 3, String.format("ohne Wind breitet es sich gleichmäßig aus (O %.1f, W %.1f)", eastCalm, westCalm));
        check(burn(7, 1, 0, 0.9, 0.0)[0] == 1, "bei Trockenheit 0 (Winter, Regen) breitet sich nichts aus");
        check(FireSpread.dryness(dev.mathcraft.model.Season.SUMMER, false) > FireSpread.dryness(dev.mathcraft.model.Season.SPRING, false)
                        && FireSpread.dryness(dev.mathcraft.model.Season.WINTER, false) == 0.0
                        && FireSpread.dryness(dev.mathcraft.model.Season.SUMMER, true) < 0.3,
                "Sommer trocken, Winter nie, Regen löscht fast alles");
        double down = FireSpread.ignitionProbability(0.2, 1, 1, 0, 1, 1, 0);
        double up = FireSpread.ignitionProbability(0.2, 1, 1, 0, 1, -1, 0);
        check(down > 2.5 * up, String.format("Zündwahrscheinlichkeit mit Wind %.2f, gegen Wind %.2f", down, up));
    }

    /** Gelände aus Höhenfeld; links Meer, dazwischen ein Gebirgszug quer zum Wind. */
    static final class TGrid implements Climate.Terrain {
        final int n;
        final double[][] h;
        final boolean[][] water;
        final boolean[][] known;

        TGrid(int n) {
            this.n = n;
            this.h = new double[n][n];
            this.water = new boolean[n][n];
            this.known = new boolean[n][n];
            for (boolean[] row : known) {
                java.util.Arrays.fill(row, true);
            }
        }

        @Override
        public boolean known(int i, int j) {
            return known[i][j];
        }

        @Override
        public double height(int i, int j) {
            return h[i][j];
        }

        @Override
        public boolean water(int i, int j) {
            return water[i][j];
        }
    }

    static TGrid ridgeWorld(double peak, boolean ocean) {
        TGrid g = new TGrid(60);
        for (int i = 0; i < 60; i++) {
            for (int j = 0; j < 60; j++) {
                g.water[i][j] = ocean && i < 8;
                if (i >= 28 && i <= 36) {
                    g.h[i][j] = Math.max(0, peak * (1 - Math.abs(i - 32) / 4.0));
                }
            }
        }
        return g;
    }

    static void climate() {
        System.out.println("Klima: Wind, Wolken und Regenschatten");
        Climate.Params p = Climate.Params.defaults();
        double d = Math.sqrt(0.5);

        TGrid g = ridgeWorld(60, true);
        Climate.Field f = Climate.compute(g, 60, 1, 0, 0.5, p);
        double rainFlat = f.rain[20][30];
        double rainSlope = f.rain[30][30];
        check(rainSlope > 10 * rainFlat, String.format("Regen am Hang (%.3f) viel stärker als im Flachland davor (%.4f)", rainSlope, rainFlat));
        check(f.zone(30, 30) == Climate.Zone.WET && f.zone(31, 30) == Climate.Zone.WET, "Luv-Hang ist feucht");
        check(f.zone(45, 30) == Climate.Zone.DRY, String.format("hinter dem Gebirge ist es trocken (Feuchte %.2f)", f.humidity[45][30]));
        check(f.zone(20, 30) == Climate.Zone.NEUTRAL, String.format("davor im Flachland normal (Feuchte %.2f)", f.humidity[20][30]));
        check(f.humidity[58][30] > f.humidity[40][30], String.format("weit hinter dem Gebirge erholt sich die Luft (%.2f -> %.2f)", f.humidity[40][30], f.humidity[58][30]));
        check(f.cloud[30][30] > 0.6 && f.cloud[45][30] < 0.05, String.format("viele Wolken am Hang (%.2f), keine dahinter (%.2f)", f.cloud[30][30], f.cloud[45][30]));

        boolean bounds = true;
        double worstBudget = 0;
        for (int i = 0; i < 60; i++) {
            for (int j = 0; j < 60; j++) {
                bounds &= f.humidity[i][j] >= 0 && f.humidity[i][j] <= 1.0 + 1e-12 && f.rain[i][j] >= 0
                        && f.cloud[i][j] >= 0 && f.cloud[i][j] <= 1.0;
            }
        }
        for (int j = 0; j < 60; j++) {
            double rainSum = 0, evapSum = 0;
            for (int i = 0; i < 60; i++) {
                rainSum += f.rain[i][j];
                evapSum += f.evaporation[i][j];
            }
            worstBudget = Math.max(worstBudget, Math.abs(p.baseline() + evapSum - rainSum - f.humidity[59][j]));
        }
        check(bounds, "Feuchte zwischen 0 und 1, Regen nie negativ, Wolken zwischen 0 und 1");
        check(worstBudget < 1e-9, "Wasserbilanz stimmt in jeder Zeile: Anfang + Verdunstung = Regen + Rest (Abweichung " + worstBudget + ")");

        double q10 = Climate.compute(ridgeWorld(10, true), 60, 1, 0, 0.5, p).humidity[45][30];
        double q30 = Climate.compute(ridgeWorld(30, true), 60, 1, 0, 0.5, p).humidity[45][30];
        double q60 = f.humidity[45][30];
        check(q10 > q30 && q30 > q60, String.format("je höher der Berg, desto trockener dahinter (10: %.2f, 30: %.2f, 60: %.2f)", q10, q30, q60));
        check(q10 > p.dryHumidity(), "ein kleiner Hügel wirft keinen Regenschatten");

        Climate.Field flat = Climate.compute(ridgeWorld(0, true), 60, 1, 0, 0.5, p);
        boolean flatNormal = true;
        for (int i = 10; i < 60; i++) {
            for (int j = 0; j < 60; j++) {
                flatNormal &= flat.zone(i, j) == Climate.Zone.NEUTRAL;
            }
        }
        check(flatNormal, "ohne Berge gibt es weder Regenschatten noch Staubereiche");

        Climate.Field west = Climate.compute(ridgeWorld(60, true), 60, -1, 0, 0.5, p);
        check(west.zone(15, 30) == Climate.Zone.NEUTRAL || west.zone(15, 30) == Climate.Zone.DRY, "Wind nach Westen: Westseite liegt jetzt im Schatten");
        check(west.zone(15, 30) == Climate.Zone.DRY && west.zone(34, 30) == Climate.Zone.WET && west.zone(45, 30) == Climate.Zone.NEUTRAL,
                "Wind nach Westen: trocken im Westen, feucht am Osthang, davor normal");

        Climate.Field diag = Climate.compute(ridgeWorld(60, true), 60, d, d, 0.5, p);
        check(diag.zone(45, 45) == Climate.Zone.DRY && diag.zone(25, 25) != Climate.Zone.DRY,
                "Wind nach Südosten: Gebirge wirft ebenfalls einen Schatten");

        double strong = Climate.compute(ridgeWorld(60, true), 60, 1, 0, 1.0, p).rain[30][30];
        double weak = Climate.compute(ridgeWorld(60, true), 60, 1, 0, 0.0, p).rain[30][30];
        check(strong > weak, String.format("stärkerer Wind bringt mehr Regen am Hang (%.3f > %.3f)", strong, weak));

        SplittableRandom rng = new SplittableRandom(3);
        for (double noise : new double[]{2, 3}) {
            TGrid bumpy = new TGrid(60);
            for (int i = 0; i < 60; i++) {
                for (int j = 0; j < 60; j++) {
                    bumpy.h[i][j] = 70 + (rng.nextDouble() * 2 - 1) * noise;
                }
            }
            Climate.Field bf = Climate.compute(bumpy, 60, 1, 0, 0.5, p);
            double minQ = 9;
            int notNeutral = 0;
            int dryCells = 0;
            for (int i = 0; i < 60; i++) {
                for (int j = 0; j < 60; j++) {
                    minQ = Math.min(minQ, bf.humidity[i][j]);
                    if (bf.zone(i, j) != Climate.Zone.NEUTRAL) {
                        notNeutral++;
                    }
                    if (bf.zone(i, j) == Climate.Zone.DRY) {
                        dryCells++;
                    }
                }
            }
            if (noise == 2) {
                check(dryCells == 0 && notNeutral <= 36 && minQ > 0.25,
                        String.format("holpriges Flachland (zufällig ±2 Blöcke je Zelle): nie trocken, höchstens 1 %% der Zellen auffällig (%d von 3600, geringste Feuchte %.2f)", notNeutral, minQ));
            } else {
                check(dryCells == 0 && notNeutral <= 72,
                        String.format("sehr holpriges Flachland (±3): nie trocken, höchstens 2 %% der Zellen auffällig (%d von 3600)", notNeutral));
            }
        }

        TGrid ramp = new TGrid(60);
        TGrid hills = new TGrid(60);
        for (int i = 0; i < 60; i++) {
            for (int j = 0; j < 60; j++) {
                ramp.h[i][j] = 64 + i;
                hills.h[i][j] = 70 + 4 * Math.sin(i / 25.0 * 2 * Math.PI) * Math.cos(j / 30.0 * 2 * Math.PI) + (rng.nextDouble() * 2 - 1);
            }
        }
        Climate.Field rf = Climate.compute(ramp, 60, 1, 0, 0.5, p);
        Climate.Field hf = Climate.compute(hills, 60, 1, 0, 0.5, p);
        boolean gentle = true;
        for (int i = 0; i < 60; i++) {
            for (int j = 0; j < 60; j++) {
                gentle &= rf.zone(i, j) == Climate.Zone.NEUTRAL && hf.zone(i, j) == Climate.Zone.NEUTRAL;
            }
        }
        check(gentle, String.format("lange sanfte Rampe (1 Block pro Zelle) und sanfte Hügel verändern nichts (Feuchte am Ende der Rampe %.2f)", rf.humidity[59][30]));

        TGrid gaps = ridgeWorld(60, true);
        for (int i = 0; i < 60; i++) {
            for (int j = 0; j < 60; j++) {
                gaps.known[i][j] = rng.nextDouble() > 0.3;
            }
        }
        Climate.Field gf = Climate.compute(gaps, 60, d, -d, 0.7, p);
        boolean gapsOk = true;
        for (int i = 0; i < 60; i++) {
            for (int j = 0; j < 60; j++) {
                gapsOk &= !Double.isNaN(gf.humidity[i][j]) && gf.humidity[i][j] >= 0 && gf.humidity[i][j] <= 1.0 + 1e-12;
                if (!gaps.known[i][j]) {
                    gapsOk &= gf.zone(i, j) == Climate.Zone.NEUTRAL;
                }
            }
        }
        check(gapsOk, "nicht geladene Zellen (30 %) bringen nichts durcheinander und bleiben neutral");

        Wind w = new Wind(42);
        double dotMin = 1;
        double rawMin = 1;
        boolean unitOk = true;
        boolean strengthOk = true;
        Wind.State first = w.climate(0);
        Wind.State rawFirst = w.at(0);
        for (long t = 0; t < 24000L * 40; t += 97) {
            Wind.State c = w.climate(t);
            unitOk &= Math.abs(Math.hypot(c.dirX(), c.dirZ()) - 1.0) < 1e-9;
            strengthOk &= Math.abs(c.strength() - w.at(t).strength()) < 1e-12;
            dotMin = Math.min(dotMin, c.dirX() * first.dirX() + c.dirZ() * first.dirZ());
            Wind.State r = w.at(t);
            rawMin = Math.min(rawMin, r.dirX() * rawFirst.dirX() + r.dirZ() * rawFirst.dirZ());
        }
        double climateSwing = Math.toDegrees(Math.acos(Math.max(-1, dotMin)));
        double rawSwing = Math.toDegrees(Math.acos(Math.max(-1, rawMin)));
        check(unitOk && strengthOk, "Klimawind ist ein Einheitsvektor mit der Stärke des Wetterwinds");
        check(climateSwing < 61, String.format("Klimawind bleibt nahe an der Hauptrichtung (größte Abweichung zwischen zwei Zeitpunkten %.0f Grad)", climateSwing));
        check(rawSwing > 90, String.format("der Wetterwind allein schwankt viel stärker (%.0f Grad)", rawSwing));
    }

    static void precipitation() {
        System.out.println("Niederschlag: Schnee und Regen");
        Season w = Season.WINTER, sp = Season.SPRING, su = Season.SUMMER, au = Season.AUTUMN;
        check(Precipitation.snowline(w) < Precipitation.snowline(au) && Precipitation.snowline(au) < Precipitation.snowline(sp)
                && Precipitation.snowline(sp) < Precipitation.snowline(su), "Schneegrenze: Winter ganz unten, dann Herbst, Frühling, Sommer ganz oben");

        Precipitation.Result flat = Precipitation.at(w, 70, 0.45, 0.004);
        Precipitation.Result lee = Precipitation.at(w, 70, 0.04, 0.0005);
        Precipitation.Result windward = Precipitation.at(w, 100, 0.30, 0.20);
        check(flat.kind() == Precipitation.Kind.SNOW && flat.intensity() > 0.45 && flat.intensity() < 0.6,
                String.format("Winter, Flachland: leichter Schneefall (Stärke %.2f)", flat.intensity()));
        check(lee.kind() == Precipitation.Kind.NONE, String.format("Winter, trockene Luft hinter Bergen: kein Niederschlag (Stärke %.2f)", lee.intensity()));
        check(windward.kind() == Precipitation.Kind.SNOW && windward.intensity() > 0.99, "Winter, Regenseite: starker Schneefall");

        check(Precipitation.at(su, 70, 0.30, 0.20).kind() == Precipitation.Kind.RAIN, "Sommer, Regenseite im Tal: Regen");
        check(Precipitation.at(su, 200, 0.30, 0.20).kind() == Precipitation.Kind.SNOW, "Sommer, Gipfel über der Schneegrenze: Schnee");
        check(Precipitation.at(su, 70, 0.45, 0.004).kind() == Precipitation.Kind.NONE, "Sommer, Flachland: kein Niederschlag");
        check(Precipitation.at(sp, 140, 0.30, 0.20).kind() == Precipitation.Kind.SNOW && Precipitation.at(sp, 100, 0.30, 0.20).kind() == Precipitation.Kind.RAIN,
                "Frühling: ab 130 Schnee, darunter Regen");
        check(Precipitation.at(au, 120, 0.30, 0.20).kind() == Precipitation.Kind.SNOW && Precipitation.at(au, 100, 0.30, 0.20).kind() == Precipitation.Kind.RAIN,
                "Herbst: ab 110 Schnee, darunter Regen");

        SplittableRandom rng = new SplittableRandom(8);
        boolean bounds = true;
        boolean monotone = true;
        for (int i = 0; i < 5000; i++) {
            Season s = Season.values()[rng.nextInt(4)];
            double hum = rng.nextDouble();
            double rain = rng.nextDouble() * 0.5;
            double a = Precipitation.intensity(s, hum, rain);
            bounds &= a >= 0 && a <= 1;
            monotone &= Precipitation.intensity(s, hum, rain + 0.01) >= a && Precipitation.intensity(s, Math.min(1, hum + 0.05), rain) >= a;
        }
        check(bounds && monotone, "Stärke liegt zwischen 0 und 1 und wächst mit Regenmenge und Feuchte");

        Climate.Field f = Climate.compute(ridgeWorld(60, true), 60, 1, 0, 0.5, Climate.Params.defaults());
        Precipitation.Result flatField = Precipitation.at(w, 70, f.humidity[20][30], f.rain[20][30]);
        Precipitation.Result slopeField = Precipitation.at(w, 90, f.humidity[30][30], f.rain[30][30]);
        Precipitation.Result leeField = Precipitation.at(w, 70, f.humidity[45][30], f.rain[45][30]);
        check(slopeField.intensity() > flatField.intensity() && flatField.intensity() > leeField.intensity()
                        && slopeField.kind() == Precipitation.Kind.SNOW && leeField.kind() == Precipitation.Kind.NONE,
                String.format("Winter am Gebirge: Stärke Hang %.2f > davor %.2f > dahinter %.2f (dort fällt nichts)",
                        slopeField.intensity(), flatField.intensity(), leeField.intensity()));
        check(Precipitation.at(su, 70, f.humidity[30][30], f.rain[30][30]).kind() == Precipitation.Kind.RAIN
                        && Precipitation.at(su, 70, f.humidity[45][30], f.rain[45][30]).kind() == Precipitation.Kind.NONE,
                "Sommer am Gebirge: Regen am Hang, dahinter nichts");
    }

    static void landscape() {
        System.out.println("Landschaftswandel");
        SplittableRandom rng = new SplittableRandom(11);
        int trials = 300;

        long stepsSlow = 0, stepsFast = 0;
        boolean allSand = true;
        boolean oneAtATime = true;
        for (int speedRun = 0; speedRun < 2; speedRun++) {
            double speed = speedRun == 0 ? 1.0 : 4.0;
            for (int t = 0; t < trials; t++) {
                Landscape.Ground g = Landscape.Ground.GRASS;
                Landscape.Cover c = Landscape.Cover.GRASS;
                int steps = 0;
                while (steps < 5000) {
                    Optional<Landscape.Change> ch = Landscape.next(Climate.Zone.DRY, g, c, false, speed, true, rng);
                    steps++;
                    if (ch.isPresent()) {
                        oneAtATime &= ch.get().ground() == g || ch.get().cover() == c;
                        g = ch.get().ground();
                        c = ch.get().cover();
                    }
                    if (g == Landscape.Ground.SAND && Landscape.next(Climate.Zone.DRY, g, c, false, speed, true, rng).isEmpty()
                            && (c == Landscape.Cover.NONE || c == Landscape.Cover.DEAD_BUSH)) {
                        break;
                    }
                }
                allSand &= g == Landscape.Ground.SAND && (c == Landscape.Cover.NONE || c == Landscape.Cover.DEAD_BUSH);
                if (speedRun == 0) {
                    stepsSlow += steps;
                } else {
                    stepsFast += steps;
                }
            }
        }
        check(allSand, "im Regenschatten wird aus Gras am Ende Sand ohne Pflanzen (oder mit Dornbusch)");
        check(oneAtATime, "ein Schritt ändert nie Boden und Bewuchs zugleich");
        check(stepsFast < stepsSlow, String.format("höheres Tempo geht schneller (%.0f gegen %.0f Schritte im Mittel)", stepsFast / (double) trials, stepsSlow / (double) trials));

        boolean waterSafe = true;
        for (Landscape.Ground g : Landscape.Ground.values()) {
            for (Landscape.Cover c : Landscape.Cover.values()) {
                for (int i = 0; i < 300; i++) {
                    waterSafe &= Landscape.next(Climate.Zone.DRY, g, c, true, 1, true, rng).isEmpty();
                    waterSafe &= Landscape.next(Climate.Zone.NEUTRAL, g, c, false, 1, true, rng).isEmpty();
                }
            }
        }
        check(waterSafe, "nahe Wasser bleibt es grün, in normaler Zone ändert sich nichts");

        boolean untouched = true;
        for (Climate.Zone z : Climate.Zone.values()) {
            for (int i = 0; i < 500; i++) {
                untouched &= Landscape.next(z, Landscape.Ground.OTHER, Landscape.Cover.NONE, false, 5, true, rng).isEmpty();
                untouched &= Landscape.next(z, Landscape.Ground.GRASS, Landscape.Cover.OTHER, false, 5, true, rng).isEmpty();
            }
        }
        check(untouched, "fremde Blöcke (Ackerland, Wege, hohes Gras, Blumenbeete ...) bleiben unangetastet");

        int[] cover = new int[Landscape.Cover.values().length];
        int[] coverNoTrees = new int[Landscape.Cover.values().length];
        boolean wetEndsGreen = true;
        for (int run = 0; run < 2; run++) {
            for (int t = 0; t < 3000; t++) {
                Landscape.Ground g = Landscape.Ground.COARSE_DIRT;
                Landscape.Cover c = Landscape.Cover.NONE;
                for (int s = 0; s < 3000; s++) {
                    Optional<Landscape.Change> ch = Landscape.next(Climate.Zone.WET, g, c, false, 1.0, run == 0, rng);
                    if (ch.isPresent()) {
                        g = ch.get().ground();
                        c = ch.get().cover();
                    }
                }
                wetEndsGreen &= g == Landscape.Ground.GRASS && c != Landscape.Cover.NONE;
                (run == 0 ? cover : coverNoTrees)[c.ordinal()]++;
            }
        }
        check(wetEndsGreen, "auf der Regenseite wird aus grober Erde Erde, dann Gras mit Bewuchs");
        int grass = cover[Landscape.Cover.GRASS.ordinal()];
        int flowers = cover[Landscape.Cover.FLOWER.ordinal()];
        int ferns = cover[Landscape.Cover.FERN.ordinal()];
        int saplings = cover[Landscape.Cover.SAPLING.ordinal()];
        check(grass > 0.8 * 3000 && flowers > 30 && flowers < 200 && ferns > 150, String.format("Bewuchs: Gras %d, Farn %d, Blumen %d, Setzlinge %d von 3000", grass, ferns, flowers, saplings));
        check(saplings > 5 && coverNoTrees[Landscape.Cover.SAPLING.ordinal()] == 0, "Setzlinge nur, wenn Bäume eingeschaltet sind");

        boolean sandStays = true;
        for (int i = 0; i < 1000; i++) {
            sandStays &= Landscape.next(Climate.Zone.WET, Landscape.Ground.SAND, Landscape.Cover.NONE, false, 5, true, rng).isEmpty();
        }
        check(sandStays, "Sand wird auch im Regen nicht zu Gras");

        boolean deadBushGoes = false;
        for (int i = 0; i < 100; i++) {
            Optional<Landscape.Change> ch = Landscape.next(Climate.Zone.WET, Landscape.Ground.DIRT, Landscape.Cover.DEAD_BUSH, false, 1, true, rng);
            if (ch.isPresent() && ch.get().cover() == Landscape.Cover.NONE) {
                deadBushGoes = true;
            }
        }
        check(deadBushGoes, "Dornbüsche verschwinden, wenn es feucht wird");
    }

    // ------------------------------------------------------------------ Dörfer

    static void villageGrowth() {
        System.out.println("Dorfwachstum");
        VillageGrowth.Params p = VillageGrowth.Params.defaults(40);
        SplittableRandom rng = new SplittableRandom(11);

        check(VillageGrowth.tier(5, 24) == VillageGrowth.Tier.WEILER
                && VillageGrowth.tier(8, 24) == VillageGrowth.Tier.DORF
                && VillageGrowth.tier(23, 24) == VillageGrowth.Tier.DORF
                && VillageGrowth.tier(24, 24) == VillageGrowth.Tier.STADT, "Stufen: Weiler unter 8 Betten, Stadt ab der Schwelle");
        check(VillageGrowth.tier(11, 3) == VillageGrowth.Tier.DORF && VillageGrowth.tier(12, 3) == VillageGrowth.Tier.STADT,
                "Die Stadt-Schwelle fällt nie unter 12 Betten");

        // Ein Dorf über 600 Tage simulieren.
        int beds = 8;
        int villagers = 5;
        int houses = 0;
        double pros = 0;
        boolean overfull = false;
        boolean negative = false;
        int[] bedsAtDay = new int[601];
        int cityDay = -1;
        int maxPerDay = 0;
        for (int d = 0; d <= 600; d++) {
            bedsAtDay[d] = beds;
            Season season = Season.at(d * Season.TICKS_PER_DAY, 8).season();
            VillageGrowth.Result r = VillageGrowth.day(p, season, 1.0, beds, villagers, houses, pros, rng);
            villagers += r.immigrants();
            int built = 0;
            if (r.buildHouse()) {
                houses++;
                built++;
                beds += VillageGrowth.BEDS_PER_HOUSE;
            }
            maxPerDay = Math.max(maxPerDay, built);
            pros = r.prosperity();
            overfull |= villagers > beds;
            negative |= pros < 0;
            if (cityDay < 0 && VillageGrowth.tier(beds, 24) == VillageGrowth.Tier.STADT) {
                cityDay = d;
            }
        }
        System.out.printf("        Tag 100: %d Betten, Tag 200: %d, Tag 600: %d (%d Häuser), Stadt ab Tag %d%n",
                bedsAtDay[100], bedsAtDay[200], beds, houses, cityDay);
        check(!overfull, "Es ziehen nie mehr Bewohner zu, als Betten frei sind");
        check(!negative, "Wohlstand wird nie negativ");
        check(maxPerDay <= VillageGrowth.MAX_HOUSES_PER_DAY, "höchstens ein Haus pro Tag");
        check(houses <= 40, "Das Haus-Limit wird eingehalten (" + houses + " von höchstens 40)");
        check(cityDay > 0 && cityDay < 120, "Ein Weiler wird innerhalb von 120 Tagen zur Stadt (Tag " + cityDay + ")");
        check(houses >= 36, "Das Dorf wächst bis nahe ans Limit (" + houses + " Häuser nach 600 Tagen)");
        int firstHundred = bedsAtDay[100] - bedsAtDay[0];
        int lastHundred = bedsAtDay[600] - bedsAtDay[500];
        check(lastHundred < firstHundred, "Das Wachstum verlangsamt sich: " + firstHundred + " neue Betten in den ersten 100 Tagen, "
                + lastHundred + " in den letzten 100");

        // Jahreszeit: im Winter ziehen weniger zu als im Frühling.
        int winter = 0;
        int spring = 0;
        for (int i = 0; i < 20000; i++) {
            winter += VillageGrowth.day(p, Season.WINTER, 1.0, 40, 10, 5, 0, rng).immigrants();
            spring += VillageGrowth.day(p, Season.SPRING, 1.0, 40, 10, 5, 0, rng).immigrants();
        }
        check(winter < 0.6 * spring, "Im Winter ziehen deutlich weniger zu (" + winter + " gegen " + spring + " im Frühling)");

        VillageGrowth.Result stop = VillageGrowth.day(p, Season.SPRING, 0.0, 10, 5, 0, 50, rng);
        check(stop.immigrants() == 0 && !stop.buildHouse(), "Tempo 0: kein Wachstum");
        VillageGrowth.Result dead = VillageGrowth.day(p, Season.SPRING, 1.0, 10, 0, 0, 50, rng);
        check(dead.immigrants() == 0 && !dead.buildHouse(), "Ohne Bewohner wächst nichts");
        VillageGrowth.Result homeless = VillageGrowth.day(p, Season.SPRING, 1.0, 0, 3, 0, 100, rng);
        check(homeless.buildHouse(), "Bewohner ohne Betten bauen sofort ein Haus, wenn sie es sich leisten können");
        VillageGrowth.Result poor = VillageGrowth.day(p, Season.SPRING, 1.0, 0, 3, 0, 0, rng);
        check(!poor.buildHouse(), "Ohne Wohlstand wird nicht gebaut (Einkommen eines Tages reicht nicht)");
        check(VillageGrowth.houseCost(p, 20) > VillageGrowth.houseCost(p, 2), "Jedes weitere Haus ist teurer");

        check(VillageGrowth.pairsWanted(4) == 0 && VillageGrowth.pairsWanted(5) == 1 && VillageGrowth.pairsWanted(27) == 5,
                "Je 5 Bewohner ein Ritter und ein Bogenschütze");
        check(VillageGrowth.captainsWanted(24) == 0 && VillageGrowth.captainsWanted(25) == 1
                && VillageGrowth.captainsWanted(50) == 2, "Je 10 Ritter und Schützen ein Hauptmann");
    }

    static void villageLayout() {
        System.out.println("Bauplätze");
        List<VillageLayout.Plot> plots = VillageLayout.plots(VillageLayout.OPEN_RADIUS);
        check(plots.size() == 80, "Radius 44: 80 Bauplätze (9 x 9 Raster ohne die Mitte), gefunden: " + plots.size());
        check(VillageLayout.plots(10).isEmpty(), "Unter 11 Blöcken Radius gibt es keinen Bauplatz");
        check(VillageLayout.plots(18).size() == 8, "Radius 18: 8 Bauplätze rund um die Mitte");

        boolean sorted = true;
        boolean facingOk = true;
        boolean indexOk = true;
        Set<String> seen = new HashSet<>();
        int firstFour = 0;
        for (int i = 0; i < plots.size(); i++) {
            VillageLayout.Plot a = plots.get(i);
            indexOk &= a.index() == i;
            seen.add(a.dx() + "," + a.dz());
            if (i > 0) {
                VillageLayout.Plot b = plots.get(i - 1);
                sorted &= a.dx() * a.dx() + a.dz() * a.dz() >= b.dx() * b.dx() + b.dz() * b.dz();
            }
            int[] v = HouseBlueprint.vector(a.facing());
            facingOk &= v[0] * -a.dx() + v[1] * -a.dz() > 0;
            if (i < 4 && a.distance() == VillageLayout.PLOT) {
                firstFour++;
            }
        }
        check(sorted, "Bauplätze werden von innen nach außen vergeben");
        check(firstFour == 4, "Die ersten vier Bauplätze liegen direkt an der Mitte");
        check(seen.size() == plots.size() && indexOk, "Alle Bauplätze sind verschieden und durchnummeriert");
        check(facingOk, "Jede Haustür schaut zur Dorfmitte hin");

        // Keine zwei Häuser überlappen: Abstand der Mitten mindestens 11, ein Haus braucht höchstens 9.
        boolean spaced = true;
        for (VillageLayout.Plot a : plots) {
            for (VillageLayout.Plot b : plots) {
                if (a != b) {
                    spaced &= Math.max(Math.abs(a.dx() - b.dx()), Math.abs(a.dz() - b.dz())) >= 2 * VillageLayout.HOUSE_REACH + 2;
                }
            }
        }
        check(spaced, "Zwischen zwei Häusern bleibt immer mindestens ein Block Platz");
        check(VillageLayout.facingToCentre(10, 2) == 3 && VillageLayout.facingToCentre(-10, 2) == 1
                && VillageLayout.facingToCentre(2, 10) == 0 && VillageLayout.facingToCentre(2, -10) == 2,
                "Tür-Richtung: West, Ost, Nord, Süd je nach Lage");
    }

    static void houseBlueprint() {
        System.out.println("Hausplan");
        List<HouseBlueprint.Cell> base = HouseBlueprint.cells(0);
        java.util.EnumMap<HouseBlueprint.Kind, Integer> counts = new java.util.EnumMap<>(HouseBlueprint.Kind.class);
        for (HouseBlueprint.Cell c : base) {
            counts.merge(c.kind(), 1, Integer::sum);
        }
        check(counts.get(HouseBlueprint.Kind.DOOR_LOWER) == 1 && counts.get(HouseBlueprint.Kind.DOOR_UPPER) == 1, "genau eine Tür aus zwei Hälften");
        check(counts.get(HouseBlueprint.Kind.BED_FOOT) == 2 && counts.get(HouseBlueprint.Kind.BED_HEAD) == 2, "zwei Betten (je Fuß- und Kopfteil): zwei Schlafplätze");
        check(counts.get(HouseBlueprint.Kind.WORK) == 1 && counts.get(HouseBlueprint.Kind.TORCH) == 2, "ein Arbeitsblock und zwei Fackeln");
        check(counts.get(HouseBlueprint.Kind.FLOOR) == 15 && counts.get(HouseBlueprint.Kind.FOUNDATION) == 20, "Boden: 15 Dielen innen, 20 Sockelblöcke am Rand");

        Set<String> positions = new HashSet<>();
        boolean unique = true;
        for (HouseBlueprint.Cell c : base) {
            unique &= positions.add(c.dx() + "," + c.dy() + "," + c.dz());
        }
        check(unique, "Keine Zelle ist doppelt belegt");

        boolean bedsOk = true;
        for (HouseBlueprint.Cell foot : base) {
            if (foot.kind() == HouseBlueprint.Kind.BED_FOOT) {
                int[] v = HouseBlueprint.vector(foot.facing());
                boolean found = false;
                for (HouseBlueprint.Cell head : base) {
                    found |= head.kind() == HouseBlueprint.Kind.BED_HEAD && head.facing() == foot.facing()
                            && head.dx() == foot.dx() + v[0] && head.dz() == foot.dz() + v[1] && head.dy() == foot.dy();
                }
                bedsOk &= found;
            }
        }
        check(bedsOk, "Das Kopfteil jedes Bettes liegt in Blickrichtung hinter dem Fußteil");

        boolean rotationsOk = true;
        boolean reachOk = true;
        boolean doorOk = true;
        for (int rot = 0; rot < 4; rot++) {
            List<HouseBlueprint.Cell> cells = HouseBlueprint.cells(rot);
            java.util.EnumMap<HouseBlueprint.Kind, Integer> cnt = new java.util.EnumMap<>(HouseBlueprint.Kind.class);
            int[] reach = HouseBlueprint.reach(rot);
            for (HouseBlueprint.Cell c : cells) {
                cnt.merge(c.kind(), 1, Integer::sum);
                reachOk &= Math.abs(c.dx()) <= reach[0] && Math.abs(c.dz()) <= reach[1];
                if (c.kind() == HouseBlueprint.Kind.DOOR_LOWER) {
                    int[] v = HouseBlueprint.vector(rot);
                    doorOk &= c.dx() == 2 * v[0] && c.dz() == 2 * v[1] && c.facing() == rot && c.dy() == 0;
                }
            }
            rotationsOk &= cnt.equals(counts);
        }
        check(rotationsOk, "Gedreht bleibt das Haus gleich (gleiche Zahl Blöcke je Art)");
        check(reachOk, "Das Haus bleibt in jeder Drehung innerhalb seines 9 x 7 Bereichs");
        check(doorOk, "Die Tür liegt in jeder Drehung vorn und schaut nach außen");

        // Innenraum frei: zwischen Boden und Decke stehen nur Betten, Arbeitsblock und Fackeln.
        boolean interiorFree = true;
        for (HouseBlueprint.Cell c : base) {
            boolean inside = Math.abs(c.dx()) <= 2 && Math.abs(c.dz()) <= 1 && c.dy() >= 0 && c.dy() <= 2;
            if (inside) {
                interiorFree &= c.kind() == HouseBlueprint.Kind.BED_FOOT || c.kind() == HouseBlueprint.Kind.BED_HEAD
                        || c.kind() == HouseBlueprint.Kind.WORK || c.kind() == HouseBlueprint.Kind.TORCH;
            }
        }
        check(interiorFree, "Der Innenraum ist bis auf Betten, Arbeitsblock und Fackeln frei");

        // Dach dicht: über jedem Punkt des Grundrisses liegt ab Höhe 2 etwas Festes.
        Set<String> roofed = new HashSet<>();
        for (HouseBlueprint.Cell c : base) {
            if (c.dy() >= 2 && c.kind() != HouseBlueprint.Kind.TORCH) {
                roofed.add(c.dx() + "," + c.dz());
            }
        }
        boolean sealed = true;
        for (int x = -3; x <= 3; x++) {
            for (int z = -2; z <= 2; z++) {
                sealed &= roofed.contains(x + "," + z);
            }
        }
        check(sealed, "Über dem ganzen Grundriss liegen Wand oder Dach");

        boolean doorFree = true;
        for (HouseBlueprint.Cell c : base) {
            doorFree &= !(c.dx() == 0 && c.dz() == -3 && c.dy() >= 0 && c.dy() <= 1);
        }
        check(doorFree, "Vor der Tür ist bis in 2 Blöcke Höhe frei (nur das Dach ragt darüber)");
    }

    static void wallPlan() {
        System.out.println("Stadtmauer");
        check(WallPlan.radiusFor(0) == 26 && WallPlan.radiusFor(20) == 32 && WallPlan.radiusFor(44) == 56
                && WallPlan.radiusFor(100) == 56, "Mauerradius: mindestens 26, höchstens 56, sonst Bett-Abstand + 12");

        boolean allSizes = true;
        for (int r = WallPlan.MIN_RADIUS; r <= WallPlan.MAX_RADIUS; r++) {
            // Ring plus je 4 Blöcke pro Ecke, die der 7 x 7 große Turm nach innen über den Ring hinaus belegt
            int expected = (2 * r + 1) * (2 * r + 1) - (2 * r - 5) * (2 * r - 5) + 64;
            allSizes &= WallPlan.columns(r).size() == expected;
        }
        check(allSizes, "Der Ring ist für jeden Radius lückenlos (3 Blöcke dick, Türme 7 x 7)");

        int r = 30;
        List<WallPlan.Column> cols = WallPlan.columns(r);
        Set<String> seen = new HashSet<>();
        int towers = 0;
        int gates = 0;
        int pillars = 0;
        boolean merlonsOk = true;
        boolean heightsOk = true;
        for (WallPlan.Column c : cols) {
            seen.add(c.dx() + "," + c.dz());
            if (c.part() == WallPlan.Part.TOWER) {
                towers++;
            }
            if (c.openHeight() == WallPlan.GATE_HEIGHT) {
                gates++;
            }
            if (c.part() == WallPlan.Part.PILLAR) {
                pillars++;
            }
            merlonsOk &= !c.merlon() || c.part() == WallPlan.Part.OUTER || c.part() == WallPlan.Part.TOWER;
            heightsOk &= c.height() >= WallPlan.WALK_HEIGHT && c.height() > c.openHeight();
        }
        check(seen.size() == cols.size(), "Keine Säule doppelt");
        check(towers == 196, "4 Ecktürme mit je 7 x 7 Blöcken, gefunden: " + towers + " Säulen");
        check(gates == 60, "4 Tore, je 5 breit und 3 dick: " + gates + " Säulen");
        check(pillars == 24, "Zwei Torpfeiler je Tor und Ring: " + pillars + " Säulen");
        check(merlonsOk, "Zinnen nur auf der Außenmauer und den Türmen");
        check(heightsOk, "Jede Säule ist mindestens so hoch wie der Wehrgang, über jedem Tor liegt ein Sturz");

        // Vier Seiten gleich: eine Drehung um 90 Grad bildet die Mauer auf sich selbst ab.
        java.util.Map<String, WallPlan.Column> byPos = new java.util.HashMap<>();
        for (WallPlan.Column c : cols) {
            byPos.put(c.dx() + "," + c.dz(), c);
        }
        boolean symmetric = true;
        for (WallPlan.Column c : cols) {
            WallPlan.Column o = byPos.get((-c.dz()) + "," + c.dx());
            symmetric &= o != null && o.openHeight() == c.openHeight() && o.height() == c.height()
                    && o.part() == c.part() && o.merlon() == c.merlon();
        }
        check(symmetric, "Alle vier Seiten sind gleich gebaut");

        boolean postsOk = true;
        Set<String> spots = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            WallPlan.Post top = WallPlan.archerPost(r, i);
            WallPlan.Column at = byPos.get(top.dx() + "," + top.dz());
            postsOk &= at != null && at.part() == WallPlan.Part.TOWER && spots.add(top.dx() + "," + top.dz());
            WallPlan.Post gate = WallPlan.knightPost(r, i);
            postsOk &= byPos.get(gate.dx() + "," + gate.dz()) == null && spots.add(gate.dx() + "," + gate.dz());
        }
        for (int i = 0; i < 4; i++) {
            WallPlan.Post cap = WallPlan.captainPost(r, i);
            postsOk &= byPos.get(cap.dx() + "," + cap.dz()) == null && spots.add(cap.dx() + "," + cap.dz());
        }
        check(postsOk, "Für 20 Ritter, 20 Schützen und 4 Hauptleute gibt es eigene Posten");

        List<WallPlan.Ramp> ramps = WallPlan.ramps(r);
        boolean rampsOk = ramps.size() == 20;
        for (WallPlan.Ramp ramp : ramps) {
            rampsOk &= !byPos.containsKey(ramp.dx() + "," + ramp.dz());
            rampsOk &= ramp.stairIndex() >= 0 && ramp.stairIndex() < WallPlan.WALK_HEIGHT;
        }
        int topStep = 0;
        for (WallPlan.Ramp ramp : ramps) {
            if (ramp.stairIndex() == WallPlan.WALK_HEIGHT - 1) {
                topStep++;
                // die oberste Stufe liegt direkt an der Innenseite der Mauer
                rampsOk &= Math.max(Math.abs(ramp.dx()), Math.abs(ramp.dz())) == r - WallPlan.THICKNESS;
            }
        }
        check(rampsOk && topStep == 4, "Vier Treppen mit je 5 Stufen, die oberste Stufe grenzt an den Wehrgang");

        // Häuser dürfen weder die Mauer noch die Treppen berühren, auch beim größten Bauplatz-Abstand.
        boolean clear = true;
        for (int radius = WallPlan.MIN_RADIUS; radius <= WallPlan.MAX_RADIUS; radius++) {
            Set<String> blocked = new HashSet<>();
            for (WallPlan.Column c : WallPlan.columns(radius)) {
                blocked.add(c.dx() + "," + c.dz());
            }
            for (WallPlan.Ramp ramp : WallPlan.ramps(radius)) {
                blocked.add(ramp.dx() + "," + ramp.dz());
            }
            int limit = Math.min(VillageLayout.OPEN_RADIUS, VillageLayout.centreLimitInsideWall(radius));
            for (VillageLayout.Plot plot : VillageLayout.plots(limit)) {
                int[] reach = HouseBlueprint.reach(plot.facing());
                for (int dx = -reach[0]; dx <= reach[0]; dx++) {
                    for (int dz = -reach[1]; dz <= reach[1]; dz++) {
                        clear &= !blocked.contains((plot.dx() + dx) + "," + (plot.dz() + dz));
                    }
                }
            }
        }
        check(clear, "Bei jedem Mauerradius von 26 bis 56 bleiben Häuser frei von Mauer und Treppen");
    }

    static void traderMarket() {
        System.out.println("Wanderhändler");
        SplittableRandom rng = new SplittableRandom(5);
        double minM = 1;
        double maxM = -1;
        for (long d = 0; d < 1000; d++) {
            minM = Math.min(minM, TraderMarket.marketFactor(d));
            maxM = Math.max(maxM, TraderMarket.marketFactor(d));
        }
        check(minM >= -0.081 && maxM <= 0.081 && maxM - minM > 0.05, "Marktlage schwankt zwischen -8 % und +8 %");

        double[] avgDiscount = new double[3];
        for (int tier = 0; tier < 3; tier++) {
            double sum = 0;
            boolean inRange = true;
            for (int i = 0; i < 5000; i++) {
                double d = TraderMarket.discount(tier, i, rng);
                inRange &= d >= 0 && d <= 0.6;
                sum += d;
            }
            avgDiscount[tier] = sum / 5000;
            check(inRange, "Rabatt liegt in Stufe " + tier + " zwischen 0 % und 60 %");
        }
        check(avgDiscount[0] < avgDiscount[1] && avgDiscount[1] < avgDiscount[2],
                String.format("Größere Dörfer, größerer Rabatt: %.0f %%, %.0f %%, %.0f %%",
                        avgDiscount[0] * 100, avgDiscount[1] * 100, avgDiscount[2] * 100));

        double[] avgRatio = new double[3];
        double[] rareShare = new double[3];
        double[] avgCount = new double[3];
        boolean wellFormed = true;
        boolean fair = true;
        boolean unique = true;
        boolean onePerBuyback = true;
        boolean seasonOk = true;
        boolean markerOk = true;
        for (int tier = 0; tier < 3; tier++) {
            double sum = 0;
            int n = 0;
            int rare = 0;
            int deals = 0;
            int lists = 8000;
            for (int i = 0; i < lists; i++) {
                Season season = Season.values()[i % 4];
                List<TraderMarket.Deal> list = TraderMarket.extras(season, tier, i, rng);
                deals += list.size();
                wellFormed &= list.size() >= 3 && list.size() <= 6;
                Set<TraderMarket.Good> goods = new HashSet<>();
                int buybacks = 0;
                for (TraderMarket.Deal d : list) {
                    wellFormed &= d.giveCount() >= 1 && d.giveCount() <= 64 && d.payCount() >= 1 && d.payCount() <= 64
                            && d.maxUses() >= 1 && d.xp() >= 1;
                    fair &= TraderMarket.valueRatio(d) >= 1.0 - 1e-9;
                    markerOk &= (d.xp() == TraderMarket.MARKER_XP) == (d.give() == TraderMarket.Good.EMERALD);
                    sum += TraderMarket.valueRatio(d);
                    n++;
                    if (d.give() == TraderMarket.Good.EMERALD) {
                        buybacks++;
                        unique &= goods.add(d.pay());
                    } else {
                        unique &= goods.add(d.give());
                        wellFormed &= d.pay() == TraderMarket.Good.EMERALD;
                    }
                    if (d.give() == TraderMarket.Good.DIAMOND || d.give() == TraderMarket.Good.GOLDEN_APPLE
                            || d.give() == TraderMarket.Good.TOTEM) {
                        rare++;
                    }
                }
                onePerBuyback &= buybacks == 1;
                TraderMarket.Good first = list.get(0).give();
                boolean inSeason = switch (season) {
                    case SPRING -> first == TraderMarket.Good.MELON_SEEDS || first == TraderMarket.Good.PUMPKIN_SEEDS || first == TraderMarket.Good.HONEY_BOTTLE;
                    case SUMMER -> first == TraderMarket.Good.MELON_SLICE || first == TraderMarket.Good.HONEY_BOTTLE;
                    case AUTUMN -> first == TraderMarket.Good.APPLE || first == TraderMarket.Good.PUMPKIN || first == TraderMarket.Good.SWEET_BERRIES;
                    case WINTER -> first == TraderMarket.Good.COAL || first == TraderMarket.Good.BLUE_ICE;
                };
                seasonOk &= inSeason;
            }
            avgRatio[tier] = sum / n;
            rareShare[tier] = (double) rare / lists;
            avgCount[tier] = (double) deals / lists;
        }
        check(wellFormed, "Jede Angebotsliste hat 3 bis 6 Angebote mit gültigen Mengen und Preisen (1 bis 64)");
        check(fair, "Kein Angebot ist schlechter als fair: Der Spieler bekommt immer mindestens den Warenwert");
        check(unique, "Keine Ware kommt in einer Liste doppelt vor");
        check(onePerBuyback, "Immer genau ein Ankauf-Angebot (Händler kauft für Smaragde)");
        check(markerOk, "Nur das Ankauf-Angebot trägt das Kennzeichen (Erfahrung 7), an dem der Mod verbesserte Händler erkennt");
        check(seasonOk, "Das erste Angebot ist immer Saisonware der aktuellen Jahreszeit");
        check(avgRatio[0] > 1.15 && avgRatio[2] > avgRatio[0] + 0.1,
                String.format("Wert pro Angebot: Stufe 0 x%.2f, Stufe 1 x%.2f, Stufe 2 x%.2f", avgRatio[0], avgRatio[1], avgRatio[2]));
        check(rareShare[2] > 2 * rareShare[0] && rareShare[0] > 0.03,
                String.format("Schnäppchen (Diamant, goldener Apfel, Totem) pro Liste: %.0f %% / %.0f %% / %.0f %%",
                        rareShare[0] * 100, rareShare[1] * 100, rareShare[2] * 100));
        check(avgCount[2] > avgCount[0] + 1.5, String.format("Größere Dörfer, mehr Angebote: %.1f / %.1f / %.1f", avgCount[0], avgCount[1], avgCount[2]));
    }

    static void villageRegistry() {
        System.out.println("Dorfregister");
        VillageRegistry reg = new VillageRegistry();
        VillageRegistry.Village a = reg.add(100, 64, -200, 5, VillageRegistry.STYLE_OAK);
        VillageRegistry.Village b = reg.add(-500, 70, 30, 9, VillageRegistry.STYLE_DESERT);
        a.houses = 7;
        a.prosperity = 12.3456;
        a.nextPlot = 9;
        a.wallRadius = 34;
        a.wallDone = true;
        a.tier = 2;
        b.style = VillageRegistry.STYLE_DESERT;
        check(a.id != b.id, "Jedes Dorf hat eine eigene Nummer");

        VillageRegistry copy = VillageRegistry.fromText(reg.toText());
        boolean same = copy.all().size() == 2;
        if (same) {
            VillageRegistry.Village c = copy.all().get(0);
            VillageRegistry.Village d = copy.all().get(1);
            same &= c.id == a.id && c.x == 100 && c.y == 64 && c.z == -200 && c.houses == 7
                    && Math.abs(c.prosperity - 12.346) < 0.001 && c.nextPlot == 9 && c.wallRadius == 34
                    && c.wallDone && c.lastDay == 5 && c.tier == 2;
            same &= d.id == b.id && d.x == -500 && d.z == 30 && !d.wallDone && d.style == VillageRegistry.STYLE_DESERT && d.lastDay == 9;
        }
        check(same, "Speichern und Laden ergibt dieselben Dörfer");
        VillageRegistry styles = new VillageRegistry();
        styles.add(0, 64, 0, 1, VillageRegistry.STYLE_SNOWY);
        check(VillageRegistry.fromText(styles.toText()).all().iterator().next().style == VillageRegistry.STYLE_SNOWY
                && "savanna".equals(VillageRegistry.styleKey(3)) && VillageRegistry.clampStyle(99) == 4,
                "Alle fünf Dorfarten bleiben beim Speichern erhalten");
        VillageRegistry.Village c3 = copy.add(0, 64, 0, 1, VillageRegistry.STYLE_SPRUCE);
        check(c3.id > b.id, "Neue Nummern machen nach dem Laden dort weiter, wo sie aufgehört haben");

        String broken = "mathcraft-villages 1\nquatsch\n1;2;3\n7;1;2;3;x;0;0;0;0;0;0;0\n"
                + "5;10;64;10;2;NaN;1;0;0;3;0;0\n# Kommentar\n\n";
        VillageRegistry tolerant = VillageRegistry.fromText(broken);
        check(tolerant.all().size() == 1 && tolerant.all().get(0).id == 5 && tolerant.all().get(0).prosperity == 0.0,
                "Kaputte Zeilen werden übersprungen, ungültige Zahlen zu 0");
        check(VillageRegistry.fromText(null).all().isEmpty() && VillageRegistry.fromText("").all().isEmpty(),
                "Leerer oder fehlender Text ergibt ein leeres Register");

        check(reg.nearest(110, -190, 30) == a && reg.nearest(110, -190, 5) == null && reg.nearest(-490, 25, 50) == b,
                "Das nächste Dorf wird im Umkreis gefunden");
        check(reg.hasVillageWithin(120, -180, 30) && !reg.hasVillageWithin(300, 0, 30), "Doppelte Glocken desselben Dorfes werden erkannt");
    }

    static void meteorShower() {
        System.out.println("Meteore");
        java.util.SplittableRandom rng = new java.util.SplittableRandom(7);
        int[] radii = new int[dev.mathcraft.model.MeteorShower.MAX_RADIUS + 1];
        boolean distanceOk = true;
        boolean countOk = true;
        for (int i = 0; i < 20000; i++) {
            radii[dev.mathcraft.model.MeteorShower.radius(rng)]++;
            int[] o = dev.mathcraft.model.MeteorShower.offset(rng);
            double d = Math.hypot(o[0], o[1]);
            distanceOk &= d >= dev.mathcraft.model.MeteorShower.MIN_DISTANCE && d <= dev.mathcraft.model.MeteorShower.MAX_DISTANCE;
            int n = dev.mathcraft.model.MeteorShower.count(rng);
            countOk &= n >= 3 && n <= 8;
        }
        check(radii[0] == 0 && radii[1] > radii[2] && radii[2] > radii[3] && radii[4] > 0, "Kleine Krater häufig, große selten");
        check(distanceOk, "Einschläge nie direkt neben dem Spieler und nie zu weit weg");
        check(countOk, "3 bis 8 Einschläge je Schauer");
    }

    static void wallDecorations() {
        System.out.println("Mauerschmuck");
        boolean supported = true;
        boolean outside = true;
        boolean unique = true;
        boolean bedsOk = true;
        for (int r = WallPlan.MIN_RADIUS; r <= WallPlan.MAX_RADIUS; r++) {
            java.util.Map<String, WallPlan.Column> cols = new java.util.HashMap<>();
            for (WallPlan.Column c : WallPlan.columns(r)) {
                cols.put(c.dx() + "," + c.dz(), c);
            }
            Set<String> used = new HashSet<>();
            java.util.Map<String, WallPlan.Deco> heads = new java.util.HashMap<>();
            for (WallPlan.Deco d : WallPlan.decorations(r)) {
                if (d.kind() == WallPlan.DecoKind.BED_HEAD) {
                    heads.put(d.dx() + "," + d.dz(), d);
                }
            }
            for (WallPlan.Deco d : WallPlan.decorations(r)) {
                unique &= used.add(d.dx() + "," + d.dz() + "," + d.index());
                WallPlan.Column col = cols.get(d.supportDx() + "," + d.supportDz());
                supported &= col != null;
                boolean furniture = d.kind().ordinal() >= WallPlan.DecoKind.STRAW.ordinal();
                if (furniture) {
                    WallPlan.Column own = cols.get(d.dx() + "," + d.dz());
                    supported &= own != null && own.openHeight() == WallPlan.ROOM_HEIGHT && d.index() == 0;
                } else if (d.kind() != WallPlan.DecoKind.BARS && d.kind() != WallPlan.DecoKind.LANTERN) {
                    outside &= Math.max(Math.abs(d.dx()), Math.abs(d.dz())) == r + 1;
                }
                if (d.kind() == WallPlan.DecoKind.BED_FOOT) {
                    int step = d.facing() == 1 ? 1 : -1;
                    WallPlan.Deco head = heads.get((d.dx() + step) + "," + d.dz());
                    bedsOk &= head != null && head.facing() == d.facing();
                }
            }
            bedsOk &= heads.size() == 12;
        }
        check(supported, "Aller Schmuck hat eine Stütze, alle Möbel stehen im Turmzimmer");
        check(outside, "Banner, Fackeln, Gesims und Strebepfeiler sitzen außen");
        check(unique, "Nichts überschneidet sich");
        check(bedsOk, "Je Turm 3 ganze Betten (Fuß und Kopf passen zusammen)");
        long room = WallPlan.columns(30).stream().filter(c -> c.openHeight() == WallPlan.ROOM_HEIGHT).count();
        long doors = WallPlan.columns(30).stream()
                .filter(c -> c.part() == WallPlan.Part.TOWER && c.openHeight() == WallPlan.DOOR_HEIGHT).count();
        check(room == 100 && doors == 8, "Jeder Turm hat ein 5 x 5 Zimmer und zwei Eingänge");
        check(WallPlan.OUTER_HEIGHT - WallPlan.WALK_HEIGHT == 1, "Die Brüstung ist nur 1 Block hoch");
    }

    static void hamlets() {
        System.out.println("Weiler");
        boolean apart = true;
        boolean inside = true;
        boolean enough = true;
        boolean cellsFit = true;
        boolean watered = true;
        boolean closed = true;
        for (long seed = 0; seed < 500; seed++) {
            List<HamletPlan.Part> parts = HamletPlan.parts(seed);
            int houses = 0;
            int fields = 0;
            for (int i = 0; i < parts.size(); i++) {
                HamletPlan.Part a = parts.get(i);
                int[] ra = a.reach();
                houses += a.kind() == HamletPlan.Kind.HOUSE ? 1 : 0;
                fields += a.kind() == HamletPlan.Kind.FIELD ? 1 : 0;
                inside &= Math.abs(a.dx()) + ra[0] <= HamletPlan.HALF_SIZE && Math.abs(a.dz()) + ra[1] <= HamletPlan.HALF_SIZE;
                for (int j = i + 1; j < parts.size(); j++) {
                    HamletPlan.Part b = parts.get(j);
                    int[] rb = b.reach();
                    apart &= Math.abs(a.dx() - b.dx()) > ra[0] + rb[0] || Math.abs(a.dz() - b.dz()) > ra[1] + rb[1];
                }
                java.util.Map<String, HamletPlan.Mat> at = new java.util.HashMap<>();
                for (HamletPlan.Cell c : HamletPlan.cells(a, seed)) {
                    cellsFit &= Math.abs(c.dx()) <= ra[0] && Math.abs(c.dz()) <= ra[1]
                            && at.put(c.dx() + "," + c.dy() + "," + c.dz(), c.mat()) == null;
                }
                for (HamletPlan.Cell c : HamletPlan.cells(a, seed)) {
                    if (c.mat() == HamletPlan.Mat.FARMLAND) {
                        watered &= at.get(c.dx() + "," + c.dy() + ",0") == HamletPlan.Mat.WATER && Math.abs(c.dz()) <= 4;
                    }
                    if (c.mat() == HamletPlan.Mat.WATER) {
                        for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}}) {
                            closed &= at.containsKey((c.dx() + d[0]) + "," + (c.dy() + d[1]) + "," + (c.dz() + d[2]));
                        }
                    }
                }
            }
            enough &= houses >= 2 && houses <= 3 && fields >= 1;
        }
        check(apart, "Gebäude, Felder und Pferch überschneiden sich nicht");
        check(inside && cellsFit, "Alles bleibt in seinem Platz");
        check(enough, "Jeder Weiler hat 2 bis 3 Höfe und mindestens ein Feld");
        check(watered && closed, "Alle Äcker werden bewässert, das Wasser läuft nicht aus");
        boolean sites = true;
        int with = 0;
        for (int rx = -20; rx < 20; rx++) {
            for (int rz = -20; rz < 20; rz++) {
                with += HamletPlan.hasHamlet(7, rx, rz, 0.6) ? 1 : 0;
                for (int i = 0; i < HamletPlan.CANDIDATES; i++) {
                    HamletPlan.Site a = HamletPlan.candidate(7, rx, rz, i).orElseThrow();
                    sites &= a.equals(HamletPlan.candidate(7, rx, rz, i).orElseThrow())
                            && Math.floorDiv(a.x() - HamletPlan.HALF_SIZE, HamletPlan.REGION) == rx
                            && Math.floorDiv(a.z() + HamletPlan.HALF_SIZE - 1, HamletPlan.REGION) == rz;
                }
            }
        }
        check(sites, "Stellen sind je Welt fest und liegen in ihrer Region");
        check(with > 850 && with < 1070, "Etwa 60 % der Regionen haben einen Weiler (" + with + " von 1600)");
        HamletRegistry reg = new HamletRegistry();
        reg.built(1, -2, 250, -300);
        reg.none(0, 0);
        HamletRegistry back = HamletRegistry.fromText(reg.toText() + "kaputt\n");
        check(back.get(1, -2).built() && !back.get(0, 0).built() && back.nearest(0, 0).x() == 250,
                "Weiler speichern und laden");
    }

    private static void temperature() {
        var cold = new Temperature.Surroundings(0.0, Season.WINTER, true, 70, false, false, false, false, 0, 0, 0);
        var fire = new Temperature.Surroundings(0.0, Season.WINTER, true, 70, false, true, false, false, 25, 4, 0);
        var desert = new Temperature.Surroundings(2.0, Season.SUMMER, false, 70, false, false, false, false, 0, 0, 4);
        var plains = new Temperature.Surroundings(0.8, Season.SPRING, false, 70, false, false, false, false, 0, 0, 0);
        check(Temperature.felt(cold) < -10, "Winternacht im Schneeland ist bitterkalt");
        check(Temperature.felt(fire) > Temperature.COLD_BELOW, "Haus, Feuer und Leder halten warm");
        check(Temperature.felt(desert) > 42, "Wüste in Rüstung im Sommer ist sehr heiß");
        var bath = new Temperature.Surroundings(2.0, Season.SUMMER, false, 70, false, false, false, true, 0, 0, 4);
        check(Temperature.felt(bath) < Temperature.HOT_ABOVE, "Wasser kühlt auch in der Wüste");
        double p = Temperature.felt(plains);
        check(p > Temperature.COLD_BELOW && p < Temperature.HOT_ABOVE, "Die Ebene im Frühling ist angenehm");
        int body = 0;
        for (int i = 0; i < 10; i++) {
            body = Temperature.step(body, -20);
        }
        check(body == -40, "Nach zehn Sekunden bitterer Kälte beginnt man zu frieren");
        for (int i = 0; i < 5; i++) {
            body = Temperature.step(body, 18);
        }
        check(body == 0, "Im Warmen erholt man sich in wenigen Sekunden");
    }
}

