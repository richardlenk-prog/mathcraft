package dev.mathcraft.disaster;

import dev.mathcraft.config.MathcraftConfig;
import dev.mathcraft.model.Earthquake;
import dev.mathcraft.model.FireSpread;
import dev.mathcraft.model.Season;
import dev.mathcraft.model.Wind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Der Katastrophen-Spielleiter: lässt Erdbeben (und ihre Nachbeben), Lawinen im Winter und optional
 * Waldbrände zufällig auftreten und führt laufende Flutwellen und Brände weiter.
 */
public final class Disasters {
    private Disasters() {
    }

    private record Pending(long dueTick, double magnitude, int x, int z) {
    }

    private static final List<Pending> PENDING = new ArrayList<>();

    private static boolean wasDark;

    public static void reset() {
        PENDING.clear();
        Tsunami.reset();
        Wildfire.reset();
        Meteors.reset();
        wasDark = false;
    }

    /** Löst ein Erdbeben aus und plant seine Nachbeben. */
    public static void quake(ServerLevel level, int x, int z, double magnitude, long time, RandomGenerator rng) {
        Quake.trigger(level, x, z, magnitude, rng);
        for (Earthquake.Aftershock a : Earthquake.aftershocks(magnitude, rng)) {
            PENDING.add(new Pending(time + a.delayTicks(), a.magnitude(), x, z));
        }
    }

    public static void tick(ServerLevel level, List<ServerPlayer> players, long time, MathcraftConfig cfg,
                            Season.Position season, Wind.State wind, RandomGenerator rng) {
        double dryness = FireSpread.dryness(season.season(), level.isRaining());

        // Laufende Ereignisse immer weiterführen.
        Tsunami.tick();
        Meteors.tick(level, rng);
        Wildfire.tick(level, time, dryness, wind, rng);

        if (!cfg.disastersEnabled || players.isEmpty()) {
            return;
        }

        // Zufällige Erdbeben (Gutenberg-Richter): viele kleine, wenige große.
        if (cfg.quakesPerDay > 0 && rng.nextDouble() < cfg.quakesPerDay / Season.TICKS_PER_DAY) {
            ServerPlayer near = players.get(rng.nextInt(players.size()));
            int x = near.getBlockX() + rng.nextInt(121) - 60;
            int z = near.getBlockZ() + rng.nextInt(121) - 60;
            quake(level, x, z, Earthquake.sampleMagnitude(rng, 3.0, 8.0, 1.0), time, rng);
        }

        // Meteorschauer: einmal bei Einbruch der Dunkelheit ausgewürfelt.
        boolean dark = level.isDarkOutside();
        if (dark && !wasDark && rng.nextDouble() < cfg.meteorChance) {
            ServerPlayer near = players.get(rng.nextInt(players.size()));
            if (near.level() == level) {
                Meteors.shower(level, near.blockPosition(), rng);
            }
        }
        wasDark = dark;

        // Fällige Nachbeben.
        Iterator<Pending> it = PENDING.iterator();
        List<Pending> due = new ArrayList<>();
        while (it.hasNext()) {
            Pending p = it.next();
            if (time >= p.dueTick()) {
                due.add(p);
                it.remove();
            }
        }
        for (Pending p : due) {
            Quake.trigger(level, p.x(), p.z(), p.magnitude(), rng);
        }

        // Lawinen im Winter an beladenen Hängen.
        if (cfg.avalanchesEnabled && cfg.avalanchesPerDay > 0 && season.season() == Season.WINTER) {
            for (ServerPlayer player : players) {
                if (rng.nextDouble() < cfg.avalanchesPerDay / Season.TICKS_PER_DAY) {
                    Avalanche.releaseNear(level, player.blockPosition(), 48, 120, rng);
                }
            }
        }

        // Natürliche Waldbrände nur bei Trockenheit und nur, wenn in der Konfiguration eingeschaltet.
        if (cfg.wildfireNatural && dryness >= 0.5 && rng.nextDouble() < cfg.wildfiresPerDay / Season.TICKS_PER_DAY) {
            ServerPlayer near = players.get(rng.nextInt(players.size()));
            Wildfire.start(level, near.blockPosition(), 20, 40, false, rng);
        }
    }
}
