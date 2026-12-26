package dev.mathcraft.disaster;

import dev.mathcraft.model.Earthquake;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;
import java.util.random.RandomGenerator;

/**
 * Ein Erdbeben meldet sich im Chat und löst bei Spielern im Wirkradius Folgen aus: ab Magnitude 4,5
 * Lawinen am nächsten verschneiten Hang, ab 6,5 eine Flutwelle an der nächsten Küste.
 */
public final class Quake {
    private Quake() {
    }

    public static void trigger(ServerLevel level, int epicentreX, int epicentreZ, double magnitude, RandomGenerator rng) {
        if (magnitude >= 3.5) {
            Messages.broadcast(level, String.format(Locale.GERMANY, "Erdbeben der Stärke %.1f (%s)",
                    magnitude, Earthquake.describe(magnitude)));
        }
        int radius = Earthquake.radius(magnitude);
        boolean waveStarted = false;
        for (ServerPlayer player : level.players()) {
            long dx = player.getBlockX() - epicentreX;
            long dz = player.getBlockZ() - epicentreZ;
            if (dx * dx + dz * dz > (long) radius * radius) {
                continue;
            }
            BlockPos pos = player.blockPosition();
            if (Earthquake.triggersAvalanches(magnitude)) {
                Avalanche.releaseNear(level, pos, 48, Earthquake.avalancheGrains(magnitude), rng);
            }
            if (!waveStarted && Earthquake.triggersTsunami(magnitude)) {
                waveStarted = Tsunami.start(level, pos, magnitude);
            }
        }
    }
}
