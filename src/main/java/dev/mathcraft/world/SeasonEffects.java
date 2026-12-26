package dev.mathcraft.world;

import dev.mathcraft.model.Precipitation;
import dev.mathcraft.model.Season;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.random.RandomGenerator;

/**
 * Wirkt Jahreszeit und Niederschlag auf zufällige Stellen rund um einen Spieler ein.
 * <ul>
 *   <li><b>Eis:</b> Im Winter friert flaches Wasser zu, im Frühling und Sommer taut es.</li>
 *   <li><b>Schnee:</b> Wo laut {@link Precipitation} Schnee fällt, wächst die Schneedecke bis zur eingestellten Höhe
 *       (nicht auf Sand und Mesa). Das ist im Winter überall der Fall, außer hinter Bergen, wo die Luft trocken ist,
 *       an den Hängen am stärksten, und außerhalb des Winters oberhalb der Schneegrenze (Schneekappen auf Gipfeln).</li>
 *   <li><b>Tauen:</b> Außerhalb des Winters taut der Schnee unterhalb der Schneegrenze Schicht für Schicht.</li>
 * </ul>
 * Ohne Klimadaten ({@code region == null}) schneit es im Winter überall gleich stark.
 */
public final class SeasonEffects {
    private SeasonEffects() {
    }

    public static void apply(ServerLevel level, Season season, int centreX, int centreZ, int radius,
                             int attempts, int maxSnowLayers, ClimateService.Region region, RandomGenerator rng) {
        for (int i = 0; i < attempts; i++) {
            int x = centreX + rng.nextInt(2 * radius + 1) - radius;
            int z = centreZ + rng.nextInt(2 * radius + 1) - radius;
            if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
                continue;
            }
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            BlockPos top = new BlockPos(x, h - 1, z);
            BlockPos free = new BlockPos(x, h, z);

            if (season == Season.WINTER && freezeWater(level, top, free)) {
                continue;
            }
            if ((season == Season.SPRING || season == Season.SUMMER) && meltIce(level, top)) {
                continue;
            }

            Precipitation.Result fall = precipitation(season, h, x, z, region);
            if (fall.kind() == Precipitation.Kind.SNOW) {
                if (rng.nextDouble() < fall.intensity()) {
                    addSnow(level, top, free, maxSnowLayers);
                }
            } else if (season != Season.WINTER && h < Precipitation.snowline(season)) {
                meltSnow(level, top, free);
            }
        }
    }

    private static Precipitation.Result precipitation(Season season, int y, int x, int z, ClimateService.Region region) {
        if (region != null && region.contains(x, z)) {
            return Precipitation.at(season, y, region.humidityAt(x, z), region.rainAt(x, z));
        }
        return season == Season.WINTER
                ? new Precipitation.Result(Precipitation.Kind.SNOW, 1.0)
                : new Precipitation.Result(Precipitation.Kind.NONE, 0.0);
    }

    /** Position der Schneeschicht an dieser Stelle (je nach Höhenkarte über oder unter dem Messpunkt) oder null. */
    private static BlockPos snowAt(ServerLevel level, BlockPos top, BlockPos free) {
        if (level.getBlockState(free).is(Blocks.SNOW)) {
            return free;
        }
        if (level.getBlockState(top).is(Blocks.SNOW)) {
            return top;
        }
        return null;
    }

    /** Flaches Wasser (höchstens zwei Blöcke tief) friert zu; tiefes Meer bleibt offen. Gibt true zurück, wenn es Wasser war. */
    private static boolean freezeWater(ServerLevel level, BlockPos top, BlockPos free) {
        BlockState topState = level.getBlockState(top);
        BlockState freeState = level.getBlockState(free);
        if (topState.is(Blocks.WATER) && level.getFluidState(top).isSource() && freeState.isAir()) {
            if (!level.getBlockState(top.below(2)).is(Blocks.WATER)) {
                level.setBlock(top, Blocks.ICE.defaultBlockState(), Block.UPDATE_ALL);
            }
            return true;
        }
        return false;
    }

    private static boolean meltIce(ServerLevel level, BlockPos top) {
        if (level.getBlockState(top).is(Blocks.ICE) && level.getBlockState(top.below()).is(Blocks.WATER)) {
            level.setBlock(top, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            return true;
        }
        return false;
    }

    private static void addSnow(ServerLevel level, BlockPos top, BlockPos free, int maxSnowLayers) {
        BlockPos snowPos = snowAt(level, top, free);
        if (snowPos != null) {
            BlockState snow = level.getBlockState(snowPos);
            int layers = snow.getValue(BlockStateProperties.LAYERS);
            if (layers < maxSnowLayers) {
                level.setBlock(snowPos, snow.setValue(BlockStateProperties.LAYERS, layers + 1), Block.UPDATE_ALL);
            }
            return;
        }
        BlockState topState = level.getBlockState(top);
        BlockState freeState = level.getBlockState(free);
        if (freeState.isAir() && !isDryGround(topState)) {
            BlockState snow = Blocks.SNOW.defaultBlockState();
            if (snow.canSurvive(level, free)) {
                level.setBlock(free, snow, Block.UPDATE_ALL);
            }
        }
    }

    private static void meltSnow(ServerLevel level, BlockPos top, BlockPos free) {
        BlockPos snowPos = snowAt(level, top, free);
        if (snowPos == null) {
            return;
        }
        BlockState snow = level.getBlockState(snowPos);
        int layers = snow.getValue(BlockStateProperties.LAYERS);
        level.setBlock(snowPos,
                layers > 1 ? snow.setValue(BlockStateProperties.LAYERS, layers - 1) : Blocks.AIR.defaultBlockState(),
                Block.UPDATE_ALL);
    }

    private static boolean isDryGround(BlockState state) {
        return state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.SANDSTONE)
                || state.is(Blocks.TERRACOTTA);
    }
}
