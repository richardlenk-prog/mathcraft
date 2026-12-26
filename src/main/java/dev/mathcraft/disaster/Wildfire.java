package dev.mathcraft.disaster;

import dev.mathcraft.world.GameTags;
import dev.mathcraft.model.FireSpread;
import dev.mathcraft.model.Wind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Waldbrand: {@link FireSpread} entscheidet, welche Nachbarzellen Feuer fangen (windabwärts und bei
 * Trockenheit am häufigsten). Es wird nur Feuer gesetzt; Verbrennen und Löschen übernimmt Minecraft selbst.
 * Brennstoff sind Laub, Baumstämme und trockenes Gras. Feuer kann auch Holzbauten erfassen.
 */
public final class Wildfire {
    private Wildfire() {
    }

    private static final int BURN_STEPS = 4;
    private static final double BASE = 0.2;
    private static final int STEP_INTERVAL = 10;
    private static final int MAX_BURNED = 6000;
    private static final double MANUAL_MIN_DRYNESS = 0.7;

    private static final Map<Long, Integer> BURNING = new HashMap<>();
    private static final Set<Long> BURNED = new HashSet<>();
    private static ServerLevel activeLevel;
    private static double minDryness;

    public static void reset() {
        BURNING.clear();
        BURNED.clear();
        activeLevel = null;
        minDryness = 0.0;
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private static int keyX(long k) {
        return (int) (k >> 32);
    }

    private static int keyZ(long k) {
        return (int) k;
    }

    private static boolean isPlant(BlockState s) {
        return s.is(Blocks.SHORT_GRASS) || s.is(Blocks.TALL_GRASS) || s.is(Blocks.FERN) || s.is(Blocks.DEAD_BUSH);
    }

    private static boolean isFuel(ServerLevel level, int x, int z) {
        if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
            return false;
        }
        int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        BlockState top = level.getBlockState(new BlockPos(x, h - 1, z));
        if (top.is(GameTags.LEAVES) || top.is(GameTags.LOGS)) {
            return true;
        }
        return isPlant(level.getBlockState(new BlockPos(x, h, z)));
    }

    private static boolean ignite(ServerLevel level, int x, int z) {
        int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        BlockPos free = new BlockPos(x, h, z);
        BlockState state = level.getBlockState(free);
        if (!(state.isAir() || isPlant(state))) {
            return false;
        }
        BlockState fire = Blocks.FIRE.defaultBlockState();
        if (!fire.canSurvive(level, free)) {
            return false;
        }
        level.setBlock(free, fire, Block.UPDATE_ALL);
        long k = key(x, z);
        BURNING.put(k, BURN_STEPS);
        BURNED.add(k);
        return true;
    }

    /**
     * Zündet an einer brennbaren Stelle zwischen {@code minDist} und {@code maxDist} Blöcken um {@code centre}.
     * Bei {@code manual} breitet sich das Feuer auch im Frühling, Winter oder bei Regen noch etwas aus.
     */
    public static boolean start(ServerLevel level, BlockPos centre, int minDist, int maxDist, boolean manual,
                                RandomGenerator rng) {
        for (int i = 0; i < 300; i++) {
            double angle = rng.nextDouble() * Math.PI * 2;
            double r = minDist + rng.nextDouble() * Math.max(1, maxDist - minDist);
            int x = centre.getX() + (int) Math.round(Math.cos(angle) * r);
            int z = centre.getZ() + (int) Math.round(Math.sin(angle) * r);
            if (isFuel(level, x, z) && ignite(level, x, z)) {
                activeLevel = level;
                minDryness = manual ? MANUAL_MIN_DRYNESS : 0.0;
                Messages.broadcast(level, "Waldbrand! Das Feuer breitet sich mit dem Wind aus.");
                return true;
            }
        }
        return false;
    }

    /** Einmal pro Tick aufrufen. */
    public static void tick(ServerLevel level, long time, double dryness, Wind.State wind, RandomGenerator rng) {
        if (BURNING.isEmpty() || level != activeLevel || time % STEP_INTERVAL != 0) {
            return;
        }
        if (BURNED.size() > MAX_BURNED) {
            BURNING.clear();
        } else {
            WorldField field = new WorldField(level);
            double d = Math.max(dryness, minDryness);
            List<Long> keys = new ArrayList<>(BURNING.keySet());
            for (long k : keys) {
                for (FireSpread.Cell c : FireSpread.spread(field, keyX(k), keyZ(k), BASE, d,
                        wind.dirX(), wind.dirZ(), wind.strength(), rng)) {
                    ignite(level, c.x(), c.z());
                }
                int left = BURNING.get(k) - 1;
                if (left <= 0) {
                    BURNING.remove(k);
                } else {
                    BURNING.put(k, left);
                }
            }
        }
        if (BURNING.isEmpty()) {
            BURNED.clear();
            minDryness = 0.0;
            Messages.broadcast(level, "Der Waldbrand ist erloschen.");
        }
    }

    private static final class WorldField implements FireSpread.Field {
        private final ServerLevel level;

        WorldField(ServerLevel level) {
            this.level = level;
        }

        @Override
        public boolean flammable(int x, int z) {
            long k = key(x, z);
            if (BURNING.containsKey(k) || BURNED.contains(k)) {
                return false;
            }
            return isFuel(level, x, z);
        }
    }
}
