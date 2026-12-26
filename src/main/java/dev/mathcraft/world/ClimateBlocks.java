package dev.mathcraft.world;

import dev.mathcraft.model.Climate;
import dev.mathcraft.model.Landscape;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Setzt die Entscheidungen von {@link Landscape} in der Welt um. Verändert werden nur frei liegende,
 * natürliche Oberflächenblöcke (Grasblock, Erde, grobe Erde, Sand) und die Pflanzen darauf
 * (Gras, Farn, Löwenzahn, Mohn, Dornbusch, Eichen- und Birkensetzlinge). Alles andere, auch Ackerland, Wege,
 * Bäume, Dächer und Schnee, bleibt unberührt.
 */
public final class ClimateBlocks {
    private ClimateBlocks() {
    }

    /** Prüft zufällige Stellen im ganzen Klimagebiet. Gibt zurück, wie viele Blöcke sich geändert haben. */
    public static int apply(ServerLevel level, ClimateService.Region region, int attempts, double speed,
                            boolean saplings, RandomGenerator rng) {
        int changed = 0;
        for (int k = 0; k < attempts; k++) {
            int i = rng.nextInt(region.n);
            int j = rng.nextInt(region.n);
            Climate.Zone zone = region.field.zone(i, j);
            if (zone == Climate.Zone.NEUTRAL) {
                continue;
            }
            int x = (region.originX + i) * ClimateService.CELL + rng.nextInt(ClimateService.CELL);
            int z = (region.originZ + j) * ClimateService.CELL + rng.nextInt(ClimateService.CELL);
            if (changeColumn(level, x, z, zone, speed, saplings, rng)) {
                changed++;
            }
        }
        return changed;
    }

    /** Wie {@link #apply}, aber nur in der Nähe eines Punktes (für den Zeitraffer-Befehl). */
    public static int applyNear(ServerLevel level, ClimateService.Region region, int centreX, int centreZ, int radius,
                                int attempts, double speed, boolean saplings, RandomGenerator rng) {
        int changed = 0;
        for (int k = 0; k < attempts; k++) {
            int x = centreX + rng.nextInt(2 * radius + 1) - radius;
            int z = centreZ + rng.nextInt(2 * radius + 1) - radius;
            Climate.Zone zone = region.zoneAt(x, z);
            if (zone == Climate.Zone.NEUTRAL) {
                continue;
            }
            if (changeColumn(level, x, z, zone, speed, saplings, rng)) {
                changed++;
            }
        }
        return changed;
    }

    private static boolean changeColumn(ServerLevel level, int x, int z, Climate.Zone zone, double speed,
                                        boolean saplings, RandomGenerator rng) {
        if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
            return false;
        }
        int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        BlockPos groundPos = new BlockPos(x, h - 1, z);
        BlockPos coverPos = new BlockPos(x, h, z);
        BlockState groundState = level.getBlockState(groundPos);
        BlockState coverState = level.getBlockState(coverPos);
        Landscape.Ground ground = groundOf(groundState);
        Landscape.Cover cover = coverOf(coverState);
        if (ground == Landscape.Ground.OTHER || cover == Landscape.Cover.OTHER) {
            return false;
        }
        boolean nearWater = zone == Climate.Zone.DRY && nearWater(level, x, h - 1, z);
        Optional<Landscape.Change> change = Landscape.next(zone, ground, cover, nearWater, speed, saplings, rng);
        if (change.isEmpty()) {
            return false;
        }
        Landscape.Change ch = change.get();
        if (ch.ground() != ground) {
            level.setBlock(groundPos, groundBlock(ch.ground()).defaultBlockState(), Block.UPDATE_ALL);
            return true;
        }
        if (ch.cover() == Landscape.Cover.NONE) {
            level.setBlock(coverPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            return true;
        }
        if (!coverState.isAir()) {
            return false;
        }
        BlockState plant = plantBlock(ch.cover(), rng).defaultBlockState();
        if (!plant.canSurvive(level, coverPos)) {
            return false;
        }
        level.setBlock(coverPos, plant, Block.UPDATE_ALL);
        return true;
    }

    /** Liegt in 4 Blöcken Umkreis Wasser? Dann bleibt der Boden feucht (wie Ackerland neben Wasser). */
    private static boolean nearWater(ServerLevel level, int x, int y, int z) {
        for (int dx = -4; dx <= 4; dx += 2) {
            for (int dz = -4; dz <= 4; dz += 2) {
                for (int dy = -1; dy <= 0; dy++) {
                    BlockPos p = new BlockPos(x + dx, y + dy, z + dz);
                    if (level.hasChunkAt(p) && level.getBlockState(p).is(Blocks.WATER)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static Landscape.Ground groundOf(BlockState s) {
        if (s.is(Blocks.GRASS_BLOCK)) {
            return Landscape.Ground.GRASS;
        }
        if (s.is(Blocks.DIRT)) {
            return Landscape.Ground.DIRT;
        }
        if (s.is(Blocks.COARSE_DIRT)) {
            return Landscape.Ground.COARSE_DIRT;
        }
        if (s.is(Blocks.SAND)) {
            return Landscape.Ground.SAND;
        }
        return Landscape.Ground.OTHER;
    }

    private static Landscape.Cover coverOf(BlockState s) {
        if (s.isAir()) {
            return Landscape.Cover.NONE;
        }
        if (s.is(Blocks.SHORT_GRASS)) {
            return Landscape.Cover.GRASS;
        }
        if (s.is(Blocks.FERN)) {
            return Landscape.Cover.FERN;
        }
        if (s.is(Blocks.DANDELION) || s.is(Blocks.POPPY)) {
            return Landscape.Cover.FLOWER;
        }
        if (s.is(Blocks.DEAD_BUSH)) {
            return Landscape.Cover.DEAD_BUSH;
        }
        if (s.is(Blocks.OAK_SAPLING) || s.is(Blocks.BIRCH_SAPLING)) {
            return Landscape.Cover.SAPLING;
        }
        return Landscape.Cover.OTHER;
    }

    private static Block groundBlock(Landscape.Ground g) {
        return switch (g) {
            case GRASS -> Blocks.GRASS_BLOCK;
            case DIRT -> Blocks.DIRT;
            case COARSE_DIRT -> Blocks.COARSE_DIRT;
            case SAND -> Blocks.SAND;
            case OTHER -> Blocks.DIRT;
        };
    }

    private static Block plantBlock(Landscape.Cover c, RandomGenerator rng) {
        return switch (c) {
            case GRASS -> Blocks.SHORT_GRASS;
            case FERN -> Blocks.FERN;
            case FLOWER -> rng.nextBoolean() ? Blocks.DANDELION : Blocks.POPPY;
            case DEAD_BUSH -> Blocks.DEAD_BUSH;
            case SAPLING -> rng.nextBoolean() ? Blocks.OAK_SAPLING : Blocks.BIRCH_SAPLING;
            case NONE, OTHER -> Blocks.AIR;
        };
    }
}
