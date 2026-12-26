package dev.mathcraft.world;

import dev.mathcraft.model.Precipitation;
import dev.mathcraft.model.Season;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.random.RandomGenerator;

/**
 * Regen, der wirklich wirkt: Wo laut {@link Precipitation} kräftig Regen fällt, wird Ackerland unter freiem Himmel
 * voll befeuchtet. Auf der Regenseite eines Gebirges gedeiht das Ackerland also ohne Bewässerung, hinter dem Berg trocknet
 * es wie gewohnt aus. Überdachtes Ackerland bekommt keinen Regen.
 */
public final class RainEffects {
    private RainEffects() {
    }

    private static final int RADIUS = 64;
    private static final double MIN_INTENSITY = 0.3;

    /** Prüft zufällige Stellen im Umkreis des Spielers. Gibt zurück, wie viele Ackerblöcke befeuchtet wurden. */
    public static int hydrateFarmland(ServerLevel level, ServerPlayer player, ClimateService.Region region,
                                      Season season, int attempts, RandomGenerator rng) {
        int hydrated = 0;
        for (int k = 0; k < attempts; k++) {
            int x = player.getBlockX() + rng.nextInt(2 * RADIUS + 1) - RADIUS;
            int z = player.getBlockZ() + rng.nextInt(2 * RADIUS + 1) - RADIUS;
            if (!region.contains(x, z)) {
                continue;
            }
            // Schnelle Vorprüfung ohne Weltzugriff: fällt hier überhaupt kräftig Niederschlag?
            if (Precipitation.intensity(season, region.humidityAt(x, z), region.rainAt(x, z)) < MIN_INTENSITY) {
                continue;
            }
            if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
                continue;
            }
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            Precipitation.Result fall = Precipitation.at(season, h, region.humidityAt(x, z), region.rainAt(x, z));
            if (fall.kind() != Precipitation.Kind.RAIN) {
                continue;
            }
            BlockPos pos = new BlockPos(x, h - 1, z);
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.FARMLAND) && state.getValue(BlockStateProperties.MOISTURE) < 7) {
                level.setBlock(pos, state.setValue(BlockStateProperties.MOISTURE, 7), Block.UPDATE_ALL);
                hydrated++;
            }
        }
        return hydrated;
    }
}
