package dev.mathcraft.world;

import dev.mathcraft.config.MathcraftConfig;
import dev.mathcraft.model.Climate;
import dev.mathcraft.model.Season;
import dev.mathcraft.model.Wind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.random.RandomGenerator;

/**
 * Berechnet das Klima rund um jeden Spieler: {@link Climate} bekommt das Gelände der geladenen Welt als
 * Raster aus Zellen mit {@value #CELL} Blöcken Kantenlänge und liefert Feuchte, Regen und Wolkendichte.
 * Das Ergebnis wird alle {@value #RECOMPUTE_TICKS} Ticks neu berechnet und für Wolken und Landschaftswandel genutzt.
 *
 * Das Gebiet reicht weiter windaufwärts als windabwärts, weil dort die Berge liegen, die den Regen abfangen.
 * Berge außerhalb der geladenen Chunks sind unbekannt und werden ignoriert.
 */
public final class ClimateService {
    private ClimateService() {
    }

    public static final int CELL = 8;
    private static final int RECOMPUTE_TICKS = 40;

    /** Ein berechnetes Klimagebiet. Zelle (0, 0) liegt bei Zellkoordinate (originX, originZ). */
    public static final class Region {
        public final int originX;
        public final int originZ;
        public final int n;
        public final Climate.Field field;
        public final long computedAt;

        Region(int originX, int originZ, int n, Climate.Field field, long computedAt) {
            this.originX = originX;
            this.originZ = originZ;
            this.n = n;
            this.field = field;
            this.computedAt = computedAt;
        }

        private int ci(int blockX) {
            return Math.floorDiv(blockX, CELL) - originX;
        }

        private int cj(int blockZ) {
            return Math.floorDiv(blockZ, CELL) - originZ;
        }

        public boolean contains(int blockX, int blockZ) {
            int i = ci(blockX);
            int j = cj(blockZ);
            return i >= 0 && j >= 0 && i < n && j < n;
        }

        public Climate.Zone zoneAt(int blockX, int blockZ) {
            return contains(blockX, blockZ) ? field.zone(ci(blockX), cj(blockZ)) : Climate.Zone.NEUTRAL;
        }

        public double humidityAt(int blockX, int blockZ) {
            return contains(blockX, blockZ) ? field.humidity[ci(blockX)][cj(blockZ)] : 0.5;
        }

        public double rainAt(int blockX, int blockZ) {
            return contains(blockX, blockZ) ? field.rain[ci(blockX)][cj(blockZ)] : 0.0;
        }

        public double cloudAt(int blockX, int blockZ) {
            return contains(blockX, blockZ) ? field.cloud[ci(blockX)][cj(blockZ)] : 0.0;
        }
    }

    private static final Map<UUID, Region> REGIONS = new HashMap<>();

    public static void reset() {
        REGIONS.clear();
    }

    public static int radiusCells(MathcraftConfig cfg) {
        return Math.max(8, cfg.climateRadius / CELL);
    }

    /** Liest das Gelände einmal in Arrays ein, damit das Modell nicht dauernd die Welt abfragt. */
    private static final class WorldTerrain implements Climate.Terrain {
        private final boolean[][] known;
        private final double[][] height;
        private final boolean[][] water;

        WorldTerrain(ServerLevel level, int originX, int originZ, int n) {
            known = new boolean[n][n];
            height = new double[n][n];
            water = new boolean[n][n];
            int[] offsets = {2, 6};
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    int baseX = (originX + i) * CELL;
                    int baseZ = (originZ + j) * CELL;
                    boolean all = true;
                    double sum = 0;
                    int count = 0;
                    int wet = 0;
                    for (int ox : offsets) {
                        for (int oz : offsets) {
                            int x = baseX + ox;
                            int z = baseZ + oz;
                            if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
                                all = false;
                                continue;
                            }
                            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                            sum += h;
                            count++;
                            if (level.getBlockState(new BlockPos(x, h - 1, z)).is(Blocks.WATER)) {
                                wet++;
                            }
                        }
                    }
                    known[i][j] = all;
                    height[i][j] = count > 0 ? sum / count : 0.0;
                    water[i][j] = all && wet >= 3;
                }
            }
        }

        @Override
        public boolean known(int i, int j) {
            return known[i][j];
        }

        @Override
        public double height(int i, int j) {
            return height[i][j];
        }

        @Override
        public boolean water(int i, int j) {
            return water[i][j];
        }
    }

    public static Region compute(ServerLevel level, int centreX, int centreZ, int radiusCells, Wind.State wind, long time) {
        int n = 2 * radiusCells + 1;
        int cellX = Math.floorDiv(centreX, CELL) - (int) Math.round(wind.dirX() * radiusCells * 0.4);
        int cellZ = Math.floorDiv(centreZ, CELL) - (int) Math.round(wind.dirZ() * radiusCells * 0.4);
        int originX = cellX - radiusCells;
        int originZ = cellZ - radiusCells;
        WorldTerrain terrain = new WorldTerrain(level, originX, originZ, n);
        Climate.Field field = Climate.compute(terrain, n, wind.dirX(), wind.dirZ(), wind.strength(), Climate.Params.defaults());
        return new Region(originX, originZ, n, field, time);
    }

    /** Das zuletzt berechnete Klimagebiet dieses Spielers oder null (zum Beispiel wenn das Klima ausgeschaltet ist). */
    public static Region regionOf(ServerPlayer player) {
        return REGIONS.get(player.getUUID());
    }

    /** Einmal pro Tick aufrufen. {@code wind} ist der Klimawind, siehe {@link Wind#climate(long)}. */
    public static void tick(ServerLevel level, List<ServerPlayer> players, long time, Wind.State wind, Season season,
                            MathcraftConfig cfg, RandomGenerator rng) {
        if (!cfg.climateEnabled) {
            return;
        }
        int radiusCells = radiusCells(cfg);
        if (time % 200 == 0) {
            REGIONS.keySet().removeIf(id -> players.stream().noneMatch(p -> p.getUUID().equals(id)));
        }
        for (ServerPlayer player : players) {
            int px = player.getBlockX();
            int pz = player.getBlockZ();
            Region region = REGIONS.get(player.getUUID());
            if (region == null || time - region.computedAt >= RECOMPUTE_TICKS || !region.contains(px, pz)) {
                region = compute(level, px, pz, radiusCells, wind, time);
                REGIONS.put(player.getUUID(), region);
            }
            ClimateBlocks.apply(level, region, cfg.climateAttempts, cfg.climateSpeed, cfg.climateTrees, rng);
            if (cfg.rainFarmland) {
                RainEffects.hydrateFarmland(level, player, region, season, 24, rng);
            }
            if (cfg.cloudParticles && time % 4 == 0) {
                Clouds.spawn(level, player, region, wind, season, cfg.cloudDensity, rng);
            }
        }
    }
}
