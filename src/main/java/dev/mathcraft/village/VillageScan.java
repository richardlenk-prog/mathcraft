package dev.mathcraft.village;

import dev.mathcraft.world.GameTags;
import dev.mathcraft.model.VillageRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/** Liest aus der Welt, wo Dörfer liegen und wie groß sie sind. Es wird nichts verändert. */
final class VillageScan {
    private VillageScan() {
    }

    /** So weit von der Glocke werden Betten und Bewohner gezählt (Schachbrettmaß). */
    static final int RADIUS = 64;
    /** So weit um einen Spieler (in Chunks) wird nach Glocken gesucht. */
    private static final int BELL_CHUNKS = 6;

    /** Ergebnis einer Zählung. {@code complete} ist false, wenn Teile des Gebiets nicht geladen waren. */
    record Scan(int beds, int villagers, int farthestBed, boolean complete) {
    }

    /** Alle Glocken in den geladenen Chunks rund um den Spieler. */
    static List<BlockPos> findBells(ServerLevel level, ServerPlayer player) {
        return findBells(level, player.getBlockX(), player.getBlockZ());
    }

    /** Alle Glocken in den geladenen Chunks rund um einen Punkt. */
    static List<BlockPos> findBells(ServerLevel level, int x, int z) {
        List<BlockPos> out = new ArrayList<>();
        int pcx = x >> 4;
        int pcz = z >> 4;
        for (int cz = pcz - BELL_CHUNKS; cz <= pcz + BELL_CHUNKS; cz++) {
            for (int cx = pcx - BELL_CHUNKS; cx <= pcx + BELL_CHUNKS; cx++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (var blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity.getBlockState().is(Blocks.BELL)) {
                        out.add(blockEntity.getBlockPos().immutable());
                    }
                }
            }
        }
        return out;
    }

    /** Zählt Betten und Dorfbewohner im Umkreis der Dorfmitte. */
    static Scan scan(ServerLevel level, int cx, int cy, int cz) {
        for (int x = cx - RADIUS; x <= cx + RADIUS; x += 16) {
            for (int z = cz - RADIUS; z <= cz + RADIUS; z += 16) {
                if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
                    return new Scan(0, 0, 0, false);
                }
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int halves = 0;
        int farthest = 0;
        for (int x = cx - RADIUS; x <= cx + RADIUS; x++) {
            for (int z = cz - RADIUS; z <= cz + RADIUS; z++) {
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                // Betten stehen unter Dächern: von der Oberfläche etwa 9 Blöcke nach unten suchen.
                for (int y = h; y >= h - 9; y--) {
                    pos.set(x, y, z);
                    if (level.getBlockState(pos).is(GameTags.BEDS)) {
                        halves++;
                        farthest = Math.max(farthest, Math.max(Math.abs(x - cx), Math.abs(z - cz)));
                    }
                }
            }
        }
        int villagers = level.getEntitiesOfClass(Villager.class,
                new AABB(cx - RADIUS, cy - 48, cz - RADIUS, cx + RADIUS, cy + 48, cz + RADIUS)).size();
        return new Scan((halves + 1) / 2, villagers, farthest, true);
    }

    /** Welcher Baustil passt zur Umgebung? Sand ergibt Wüste, Schnee oder Podsol ergibt Fichte, sonst Eiche. */
    static int detectStyle(ServerLevel level, int cx, int cz) {
        // Zuerst nach dem Biom, wie Minecraft selbst seine fünf Dorfarten wählt.
        BlockPos centre = new BlockPos(cx, level.getHeight(Heightmap.Types.MOTION_BLOCKING, cx, cz), cz);
        var biome = level.getBiome(centre);
        if (biome.is(GameTags.VILLAGE_DESERT)) {
            return VillageRegistry.STYLE_DESERT;
        }
        if (biome.is(GameTags.VILLAGE_SAVANNA)) {
            return VillageRegistry.STYLE_SAVANNA;
        }
        if (biome.is(GameTags.VILLAGE_SNOWY)) {
            return VillageRegistry.STYLE_SNOWY;
        }
        if (biome.is(GameTags.VILLAGE_TAIGA)) {
            return VillageRegistry.STYLE_SPRUCE;
        }
        if (biome.is(GameTags.VILLAGE_PLAINS)) {
            return VillageRegistry.STYLE_OAK;
        }
        // Selbst gebaute Dörfer in anderen Biomen: nach dem Boden.
        int sand = 0;
        int cold = 0;
        for (int dx = -8; dx <= 8; dx += 4) {
            for (int dz = -8; dz <= 8; dz += 4) {
                int x = cx + dx;
                int z = cz + dz;
                if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
                    continue;
                }
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                BlockState ground = level.getBlockState(new BlockPos(x, h - 1, z));
                if (ground.is(GameTags.SAND) || ground.is(Blocks.SANDSTONE)) {
                    sand++;
                } else if (ground.is(Blocks.SNOW_BLOCK) || ground.is(Blocks.PODZOL)) {
                    cold++;
                }
            }
        }
        if (sand >= 8) {
            return VillageRegistry.STYLE_DESERT;
        }
        if (cold >= 8) {
            return VillageRegistry.STYLE_SPRUCE;
        }
        return VillageRegistry.STYLE_OAK;
    }
}
