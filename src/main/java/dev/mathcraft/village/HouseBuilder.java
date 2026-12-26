package dev.mathcraft.village;

import dev.mathcraft.world.GameTags;
import dev.mathcraft.model.HouseBlueprint;
import dev.mathcraft.model.VillageLayout;
import dev.mathcraft.model.VillageRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Plant ein Haus auf einem Bauplatz. Der Platz muss geladen, flach (höchstens 3 Blöcke Höhenunterschied),
 * trocken und natürlich sein: Wasser, Ackerland, Wege, fremde Bauten lehnt der Bauplatz ab; Bäume werden ganz gefällt.
 */
final class HouseBuilder {
    private HouseBuilder() {
    }

    /** Die Bauarbeiten für das Haus auf diesem Bauplatz, oder leer, wenn der Platz nicht geeignet ist. */
    static Optional<List<BuildQueue.Placement>> plan(ServerLevel level, VillageRegistry.Village village,
                                                     VillageLayout.Plot plot, Palette palette) {
        return plan(level, village.x + plot.dx(), village.z + plot.dz(), plot.facing(), village.houses, palette);
    }

    /** Dasselbe für eine beliebige Stelle (auch für die Höfe der Weiler). */
    static Optional<List<BuildQueue.Placement>> plan(ServerLevel level, int cx, int cz, int rot, int houseNumber,
                                                     Palette palette) {
        int[] reach = HouseBlueprint.reach(rot);
        int hx = reach[0];
        int hz = reach[1];
        // Grundriss ohne Dachüberstand
        int fx = (rot & 1) == 0 ? 3 : 2;
        int fz = (rot & 1) == 0 ? 2 : 3;

        int width = 2 * hx + 1;
        int depth = 2 * hz + 1;
        int[][] height = new int[width][depth];
        List<Integer> footprint = new ArrayList<>();
        for (int i = 0; i < width; i++) {
            for (int j = 0; j < depth; j++) {
                int x = cx - hx + i;
                int z = cz - hz + j;
                if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
                    return Optional.empty();
                }
                int h = Terrain.dryGround(level, x, z);
                if (h == Integer.MIN_VALUE) {
                    return Optional.empty();
                }
                height[i][j] = h;
                BlockState ground = level.getBlockState(new BlockPos(x, h - 1, z));
                boolean inFootprint = Math.abs(i - hx) <= fx && Math.abs(j - hz) <= fz;
                if (inFootprint) {
                    if (!isNatural(ground)) {
                        return Optional.empty();
                    }
                    footprint.add(h);
                }
            }
        }
        int[] sorted = footprint.stream().mapToInt(Integer::intValue).sorted().toArray();
        if (sorted[sorted.length - 1] - sorted[0] > 3) {
            return Optional.empty();
        }
        int g = sorted[sorted.length / 2];
        for (int i = 0; i < width; i++) {
            for (int j = 0; j < depth; j++) {
                if (height[i][j] > g + 3) {
                    return Optional.empty();
                }
            }
        }

        Set<BlockPos> felled = new HashSet<>();
        if (!Terrain.fell(level, cx - hx, cz - hz, cx + hx, cz + hz, g, g + HouseBlueprint.TOP, felled)) {
            return Optional.empty();
        }
        List<BuildQueue.Placement> out = new ArrayList<>();
        for (BlockPos log : felled) {
            out.add(new BuildQueue.Placement(log, palette.air()));
        }
        // 1. Raum freiräumen: alles im Bereich von der Bodenhöhe bis zum Dachfirst
        for (int i = 0; i < width; i++) {
            for (int j = 0; j < depth; j++) {
                for (int y = g; y <= g + HouseBlueprint.TOP; y++) {
                    BlockPos pos = new BlockPos(cx - hx + i, y, cz - hz + j);
                    if (!level.getBlockState(pos).isAir()) {
                        out.add(new BuildQueue.Placement(pos, palette.air()));
                    }
                }
            }
        }
        // 2. Wo das Gelände tiefer liegt als der Fußboden, einen Sockel darunter aufschütten
        for (int i = 0; i < width; i++) {
            for (int j = 0; j < depth; j++) {
                boolean inFootprint = Math.abs(i - hx) <= fx && Math.abs(j - hz) <= fz;
                if (!inFootprint) {
                    continue;
                }
                for (int y = height[i][j]; y <= g - 2; y++) {
                    out.add(new BuildQueue.Placement(new BlockPos(cx - hx + i, y, cz - hz + j), palette.foundationFill()));
                }
            }
        }
        // 3. Das Haus selbst
        for (HouseBlueprint.Cell cell : HouseBlueprint.cells(rot)) {
            BlockPos pos = new BlockPos(cx + cell.dx(), g + cell.dy(), cz + cell.dz());
            if (cell.kind() == HouseBlueprint.Kind.PATH && !GameTags.isSoil(level.getBlockState(pos))) {
                continue;
            }
            out.add(new BuildQueue.Placement(pos, palette.house(cell, houseNumber)));
        }
        // Von unten nach oben setzen, damit Fackeln, Türen und Betten immer ihren Untergrund finden.
        // List.sort ist stabil: Freiräumen kommt vor Bauen, wenn beides auf derselben Höhe liegt.
        out.sort(Comparator.comparingInt(p -> p.pos().getY()));
        return Optional.of(out);
    }

    /** Natürlicher Untergrund: Erde, Gras, Sand, Stein, Kies, Schneeblock, Sandstein, Ton. */
    static boolean isNatural(BlockState s) {
        return GameTags.isSoil(s) || s.is(GameTags.SAND) || s.is(Blocks.STONE) || s.is(Blocks.GRAVEL)
                || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE)
                || s.is(Blocks.TERRACOTTA);
    }
}
