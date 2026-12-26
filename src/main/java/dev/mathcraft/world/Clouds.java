package dev.mathcraft.world;

import dev.mathcraft.model.Precipitation;
import dev.mathcraft.model.Season;
import dev.mathcraft.model.Wind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.random.RandomGenerator;

/**
 * Sichtbare Wolken, Regen und Schnee aus Partikeln, passend zum Klima: viele Wolken und kräftiger Niederschlag am
 * Hang, an dem der Wind die Feuchtigkeit nach oben drückt, keine Wolken hinter hohen Bergen. Die Wolken treiben mit
 * dem Wind. Ob Schnee oder Regen fällt, entscheidet {@link Precipitation} nach Jahreszeit und Höhe.
 *
 * Das ist die Anzeige. Dass der Schnee wirklich liegen bleibt und Regen das Ackerland befeuchtet, machen
 * {@link SeasonEffects} und {@link RainEffects}. Der Wolkenhimmel von Minecraft selbst und das vanilla Wetter
 * (Regen und Gewitter für die ganze Welt) lassen sich vom Server aus nicht ortsabhängig verändern und bleiben, wie sie sind.
 */
public final class Clouds {
    private Clouds() {
    }

    /** Alle 4 Ticks pro Spieler aufrufen. */
    public static void spawn(ServerLevel level, ServerPlayer player, ClimateService.Region region, Wind.State wind,
                             Season season, double density, RandomGenerator rng) {
        int attempts = (int) Math.round(16 * density);
        double speed = 0.05 + 0.15 * wind.strength();
        for (int k = 0; k < attempts; k++) {
            int x = player.getBlockX() + rng.nextInt(113) - 56;
            int z = player.getBlockZ() + rng.nextInt(113) - 56;
            if (!region.contains(x, z)) {
                continue;
            }
            double cloud = region.cloudAt(x, z);
            if (cloud < 0.05 || rng.nextDouble() > cloud) {
                continue;
            }
            if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
                continue;
            }
            int terrain = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            int ground = Math.max(level.getSeaLevel(), terrain);
            double y = ground + 14 + rng.nextInt(6);
            double px = x + rng.nextDouble();
            double pz = z + rng.nextDouble();

            // Eine Wolkenwolke, die mit dem Wind zieht (Anzahl 0: die Werte sind dann die Bewegungsrichtung).
            level.sendParticles(ParticleTypes.CLOUD, px, y, pz, 0, wind.dirX(), 0.0, wind.dirZ(), speed);

            Precipitation.Result fall = Precipitation.at(season, terrain, region.humidityAt(x, z), region.rainAt(x, z));
            if (fall.kind() == Precipitation.Kind.NONE || rng.nextDouble() > fall.intensity()) {
                continue;
            }
            if (fall.kind() == Precipitation.Kind.RAIN) {
                level.sendParticles(ParticleTypes.FALLING_WATER, px, y - 1.0, pz, 1, 0.3, 0.0, 0.3, 0.0);
                level.sendParticles(ParticleTypes.RAIN, px, ground + 0.1, pz, 2, 0.4, 0.0, 0.4, 0.0);
            } else {
                level.sendParticles(ParticleTypes.SNOWFLAKE, px, y - 3.0, pz, 3, 1.5, 2.0, 1.5, 0.02);
                level.sendParticles(ParticleTypes.SNOWFLAKE, px, ground + 2.0, pz, 2, 1.5, 1.0, 1.5, 0.01);
            }
        }
    }
}
