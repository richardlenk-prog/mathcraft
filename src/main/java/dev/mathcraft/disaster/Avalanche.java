package dev.mathcraft.disaster;

import dev.mathcraft.model.SnowSlide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Lawine: Schneeschichten (Schneedecke aus dem Winter) rutschen vom steilsten beladenen Hang in der
 * Nähe nach unten. Es wird nur Schnee versetzt, nie etwas anderes verändert.
 */
public final class Avalanche {
    private Avalanche() {
    }

    private static final int MAX_LAYERS = 6;

    /** Sucht in {@code radius} Blöcken den lawinenreifsten Hang und lässt {@code grains} Schneeschichten abgehen. */
    public static boolean releaseNear(ServerLevel level, BlockPos centre, int radius, int grains, RandomGenerator rng) {
        WorldField field = new WorldField(level);
        SnowSlide model = new SnowSlide(1, MAX_LAYERS, 24);

        int bestX = 0;
        int bestZ = 0;
        int bestScore = 0;
        for (int i = 0; i < 400; i++) {
            int x = centre.getX() + rng.nextInt(2 * radius + 1) - radius;
            int z = centre.getZ() + rng.nextInt(2 * radius + 1) - radius;
            if (!model.isLoaded(field, x, z, 3)) {
                continue;
            }
            int score = field.snow(x, z) * 10 + model.steepness(field, x, z);
            if (score > bestScore) {
                bestScore = score;
                bestX = x;
                bestZ = z;
            }
        }
        if (bestScore == 0) {
            return false;
        }

        int moved = 0;
        for (int g = 0; g < grains; g++) {
            int x = bestX + rng.nextInt(7) - 3;
            int z = bestZ + rng.nextInt(7) - 3;
            Optional<SnowSlide.Move> move = model.slideOne(field, x, z, rng);
            if (move.isPresent() && field.apply(move.get())) {
                moved++;
            }
        }
        if (moved > 0) {
            Messages.broadcast(level, "Lawine! Schneemassen rutschen ab.");
        }
        return moved > 0;
    }

    private static final class WorldField implements SnowSlide.Field {
        private final ServerLevel level;

        WorldField(ServerLevel level) {
            this.level = level;
        }

        /** {Geländehöhe (Oberkante), Schneeschichten} oder null, wenn dort kein Schnee liegen kann. */
        private int[] probe(int x, int z) {
            if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
                return null;
            }
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            BlockState free = level.getBlockState(new BlockPos(x, h, z));
            if (free.is(Blocks.SNOW)) {
                return new int[]{h, free.getValue(BlockStateProperties.LAYERS)};
            }
            BlockPos topPos = new BlockPos(x, h - 1, z);
            BlockState top = level.getBlockState(topPos);
            if (top.is(Blocks.SNOW)) {
                return new int[]{h - 1, top.getValue(BlockStateProperties.LAYERS)};
            }
            if (free.isAir() && level.getFluidState(topPos).isEmpty() && top.isFaceSturdy(level, topPos, Direction.UP)) {
                return new int[]{h, 0};
            }
            return null;
        }

        @Override
        public int ground(int x, int z) {
            int[] p = probe(x, z);
            return p == null ? 0 : p[0];
        }

        @Override
        public int snow(int x, int z) {
            int[] p = probe(x, z);
            return p == null ? -1 : p[1];
        }

        /** Setzt einen Zug um; bei Problemen bleibt alles unverändert. */
        boolean apply(SnowSlide.Move m) {
            int[] from = probe(m.fromX(), m.fromZ());
            int[] to = probe(m.toX(), m.toZ());
            if (from == null || to == null || from[1] < 1 || to[1] >= MAX_LAYERS) {
                return false;
            }
            BlockPos fromPos = new BlockPos(m.fromX(), from[0], m.fromZ());
            BlockPos toPos = new BlockPos(m.toX(), to[0], m.toZ());
            BlockState fromState = level.getBlockState(fromPos);
            BlockState toState = level.getBlockState(toPos);
            if (!fromState.is(Blocks.SNOW)) {
                return false;
            }
            BlockState newTo;
            if (toState.is(Blocks.SNOW)) {
                newTo = toState.setValue(BlockStateProperties.LAYERS, toState.getValue(BlockStateProperties.LAYERS) + 1);
            } else {
                newTo = Blocks.SNOW.defaultBlockState();
                if (!toState.isAir() || !newTo.canSurvive(level, toPos)) {
                    return false;
                }
            }
            int layers = fromState.getValue(BlockStateProperties.LAYERS);
            level.setBlock(toPos, newTo, Block.UPDATE_ALL);
            level.setBlock(fromPos,
                    layers > 1 ? fromState.setValue(BlockStateProperties.LAYERS, layers - 1) : Blocks.AIR.defaultBlockState(),
                    Block.UPDATE_ALL);
            return true;
        }
    }
}
