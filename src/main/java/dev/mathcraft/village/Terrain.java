package dev.mathcraft.village;

import dev.mathcraft.world.GameTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Gelände beim Bauen: echte Bodenhöhe unter Bäumen und das Fällen ganzer Bäume, die im Weg stehen. */
public final class Terrain {
    private Terrain() {
    }

    private static final int MAX_TREE = 220;

    /**
     * Höhe des ersten Blocks über dem echten Boden. Stämme, Laub und Schneeschichten zählen nicht.
     * Liegt Wasser oder Lava obenauf, ist das Ergebnis {@link Integer#MIN_VALUE}.
     */
    static int dryGround(ServerLevel level, int x, int z) {
        int g = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        for (int i = 0; i < 32; i++) {
            BlockState below = level.getBlockState(new BlockPos(x, g - 1, z));
            if (!below.getFluidState().isEmpty()) {
                return Integer.MIN_VALUE;
            }
            if (below.isAir() || below.is(GameTags.LOGS) || below.is(GameTags.LEAVES) || below.is(Blocks.SNOW)) {
                g--;
            } else {
                break;
            }
        }
        return g;
    }

    /**
     * Alle Stämme des Baums, zu dem dieser Stamm gehört. Leer, wenn es kein gewachsener Baum ist
     * (ein Baum hat Laub, das nicht von Hand gesetzt wurde).
     */
    public static List<BlockPos> tree(ServerLevel level, BlockPos start) {
        List<BlockPos> logs = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(start);
        seen.add(start);
        boolean leaves = false;
        while (!open.isEmpty() && logs.size() < MAX_TREE) {
            BlockPos p = open.poll();
            logs.add(p);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos n = p.offset(dx, dy, dz);
                        if (!level.hasChunkAt(n)) {
                            continue;
                        }
                        BlockState s = level.getBlockState(n);
                        if (s.is(GameTags.LOGS)) {
                            if (seen.add(n)) {
                                open.add(n);
                            }
                        } else if (s.is(GameTags.LEAVES) && s.hasProperty(BlockStateProperties.PERSISTENT)
                                && !s.getValue(BlockStateProperties.PERSISTENT)) {
                            leaves = true;
                        }
                    }
                }
            }
        }
        return leaves ? logs : List.of();
    }

    /**
     * Prüft die Säulen eines Bauplatzes auf Stämme und merkt ganze Bäume zum Fällen vor.
     * Gibt false zurück, wenn dort Stämme stehen, die zu keinem Baum gehören (also gebaut wurden).
     */
    static boolean fell(ServerLevel level, int x0, int z0, int x1, int z1, int y0, int y1, Set<BlockPos> felled) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y <= y1; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (felled.contains(p) || !level.getBlockState(p).is(GameTags.LOGS)) {
                        continue;
                    }
                    List<BlockPos> logs = tree(level, p);
                    if (logs.isEmpty()) {
                        return false;
                    }
                    felled.addAll(logs);
                }
            }
        }
        return true;
    }
}
