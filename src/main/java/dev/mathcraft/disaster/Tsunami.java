package dev.mathcraft.disaster;

import dev.mathcraft.model.Earthquake;
import dev.mathcraft.model.FloodWave;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Flutwelle: Eine Front aus fließendem Wasser läuft vom Ufer landeinwärts. Wie weit sie kommt, bestimmt
 * {@link FloodWave} aus Wellenhöhe und Gelände. Das Wasser wird als dünnes, quellenloses Fließwasser nur in
 * Luftzellen gesetzt; es schiebt Spieler und Tiere und verschwindet nach wenigen Sekunden von selbst wieder.
 * Es werden keine festen Blöcke verändert.
 */
public final class Tsunami {
    private Tsunami() {
    }

    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final int SEARCH = 64;
    private static final int MAX_INLAND = 64;
    private static final double DECAY = 30.0;

    private static final List<Front> FRONTS = new ArrayList<>();

    private static final class Front {
        final ServerLevel level;
        final int startX;
        final int startZ;
        final int dx;
        final int dz;
        final double[] ground;
        final double sea;
        final double height;
        final int reach;
        final int halfWidth;
        double position;
        int placed;
        int age;

        Front(ServerLevel level, int startX, int startZ, int dx, int dz, double[] ground, double sea,
              double height, int reach, int halfWidth) {
            this.level = level;
            this.startX = startX;
            this.startZ = startZ;
            this.dx = dx;
            this.dz = dz;
            this.ground = ground;
            this.sea = sea;
            this.height = height;
            this.reach = reach;
            this.halfWidth = halfWidth;
        }
    }

    public static void reset() {
        FRONTS.clear();
    }

    private static boolean isWater(ServerLevel level, int x, int z) {
        int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        BlockState s = level.getBlockState(new BlockPos(x, h - 1, z));
        return s.is(Blocks.WATER) || s.is(Blocks.ICE);
    }

    /** Sucht die nächste Küste und startet eine Welle. Gibt false zurück, wenn es keine passende Küste gibt. */
    public static boolean start(ServerLevel level, BlockPos near, double magnitude) {
        int x0 = near.getX();
        int z0 = near.getZ();
        boolean inWater = isWater(level, x0, z0);

        int bestK = Integer.MAX_VALUE;
        int startX = 0;
        int startZ = 0;
        int dirX = 0;
        int dirZ = 0;
        for (int[] d : DIRS) {
            for (int k = 1; k <= SEARCH; k++) {
                int cx = x0 + d[0] * k;
                int cz = z0 + d[1] * k;
                if (!level.hasChunkAt(new BlockPos(cx, 64, cz))) {
                    break;
                }
                boolean water = isWater(level, cx, cz);
                if (inWater && !water) {
                    if (k < bestK) {
                        bestK = k;
                        startX = cx;
                        startZ = cz;
                        dirX = d[0];
                        dirZ = d[1];
                    }
                    break;
                }
                if (!inWater && water) {
                    if (k < bestK) {
                        bestK = k;
                        startX = cx - d[0];
                        startZ = cz - d[1];
                        dirX = -d[0];
                        dirZ = -d[1];
                    }
                    break;
                }
            }
        }
        if (bestK == Integer.MAX_VALUE) {
            return false;
        }

        double[] ground = new double[MAX_INLAND];
        int len = 0;
        for (int i = 0; i < MAX_INLAND; i++) {
            int cx = startX + dirX * i;
            int cz = startZ + dirZ * i;
            if (!level.hasChunkAt(new BlockPos(cx, 64, cz))) {
                break;
            }
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, cx, cz);
            ground[len++] = isWater(level, cx, cz) ? h - 3 : h;
        }
        double[] g = Arrays.copyOf(ground, len);
        double sea = level.getSeaLevel();
        double height = Earthquake.tsunamiWaveHeight(magnitude);
        int reach = FloodWave.reach(g, sea, height, DECAY);
        if (reach <= 0) {
            return false;
        }
        int halfWidth = Math.max(3, Math.min(10, 3 + (int) Math.round((magnitude - 6.0) * 2)));
        FRONTS.add(new Front(level, startX, startZ, dirX, dirZ, g, sea, height, reach, halfWidth));
        Messages.broadcast(level, String.format(Locale.GERMANY,
                "Flutwelle! Eine Welle von %.1f Blöcken Höhe rollt auf die Küste zu.", height));
        return true;
    }

    /** Einmal pro Tick aufrufen. */
    public static void tick() {
        Iterator<Front> it = FRONTS.iterator();
        while (it.hasNext()) {
            Front f = it.next();
            f.age++;
            int i = Math.min(f.placed, f.reach - 1);
            double depthHere = Math.max(0.0, FloodWave.surface(i, f.sea, f.height, DECAY) - f.ground[i]);
            f.position += FloodWave.frontSpeed(depthHere);
            while (f.placed < f.reach && f.placed <= (int) f.position) {
                placeColumn(f, f.placed);
                f.placed++;
            }
            if (f.placed >= f.reach || f.age > 1200) {
                it.remove();
            }
        }
    }

    private static void placeColumn(Front f, int i) {
        BlockState flowing = Blocks.WATER.defaultBlockState().setValue(BlockStateProperties.LEVEL, 1);
        double surface = FloodWave.surface(i, f.sea, f.height, DECAY);
        int cx = f.startX + f.dx * i;
        int cz = f.startZ + f.dz * i;
        for (int j = -f.halfWidth; j <= f.halfWidth; j++) {
            int lx = cx - f.dz * j;
            int lz = cz + f.dx * j;
            if (!f.level.hasChunkAt(new BlockPos(lx, 64, lz)) || isWater(f.level, lx, lz)) {
                continue;
            }
            int h = f.level.getHeight(Heightmap.Types.MOTION_BLOCKING, lx, lz);
            int depth = Math.min(3, FloodWave.depthBlocks(surface, h));
            for (int d = 0; d < depth; d++) {
                BlockPos p = new BlockPos(lx, h + d, lz);
                if (!f.level.getBlockState(p).isAir()) {
                    break;
                }
                f.level.setBlock(p, flowing, Block.UPDATE_ALL);
            }
        }
    }
}
