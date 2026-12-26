package dev.mathcraft.village;

import dev.mathcraft.Mathcraft;
import dev.mathcraft.config.MathcraftConfig;
import dev.mathcraft.model.Season;
import dev.mathcraft.model.VillageGrowth;
import dev.mathcraft.model.VillageLayout;
import dev.mathcraft.model.VillageRegistry;
import dev.mathcraft.model.WallPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Wachsende Dörfer. Jede Glocke in geladenen Chunks macht ein Dorf. Einmal pro Spieltag rechnet
 * {@link VillageGrowth}, ob Bewohner zuziehen und ob ein neues Haus gebaut wird. Ist ein Dorf groß genug,
 * bekommt es eine Stadtmauer (siehe {@link WallPlan}) und Wächter. Der Zustand der Dörfer steht in
 * {@code mathcraft_villages.txt} im Weltordner.
 */
public final class VillageService {
    private VillageService() {
    }

    private static final int BUILD_PER_TICK = 160;
    /** Dörfer wachsen nur, wenn ein Spieler so nah ist (dann sind auch die Chunks geladen). */
    private static final int ACTIVE_DISTANCE = 72;
    private static final int LOOKUP_DISTANCE = 160;

    private static VillageRegistry registry = new VillageRegistry();
    private static Path file;
    private static boolean dirty;
    private static final BuildQueue QUEUE = new BuildQueue();
    /** Zuletzt gezählte Betten je Dorf (nur im Speicher, für die Zahl der Wächter). */
    private static final Map<Integer, Integer> LAST_BEDS = new HashMap<>();

    // ------------------------------------------------------------------ Laden, Speichern

    public static void load(MinecraftServer server) {
        registry = new VillageRegistry();
        LAST_BEDS.clear();
        QUEUE.clear();
        try {
            file = server.getWorldPath(LevelResource.ROOT).resolve("mathcraft_villages.txt");
            if (Files.exists(file)) {
                registry = VillageRegistry.fromText(Files.readString(file, StandardCharsets.UTF_8));
            }
        } catch (IOException | RuntimeException e) {
            Mathcraft.LOGGER.warn("Dörfer konnten nicht geladen werden, sie werden neu gesucht: {}", e.toString());
        }
        Mathcraft.LOGGER.info("Mathcraft: {} Dörfer geladen", registry.all().size());
    }

    public static void save() {
        if (file == null) {
            return;
        }
        try {
            Files.writeString(file, registry.toText(), StandardCharsets.UTF_8);
            dirty = false;
        } catch (IOException e) {
            Mathcraft.LOGGER.warn("Dörfer konnten nicht gespeichert werden: {}", e.toString());
        }
    }

    public static void reset() {
        registry = new VillageRegistry();
        file = null;
        dirty = false;
        LAST_BEDS.clear();
        QUEUE.clear();
    }

    // ------------------------------------------------------------------ Takt

    public static void tick(ServerLevel level, List<ServerPlayer> players, long time, Season season,
                            MathcraftConfig cfg, RandomGenerator rng) {
        QUEUE.process(level, BUILD_PER_TICK);

        if (time % 100 == 0) {
            discover(level, players, time);
        }
        if (time % 100 == 50) {
            long day = time / Season.TICKS_PER_DAY;
            for (VillageRegistry.Village v : new ArrayList<>(registry.all())) {
                if (!playerNear(players, v) || QUEUE.isBusy(v.id)) {
                    continue;
                }
                if (cfg.villageWall && v.wallRadius > 0 && !v.wallDone) {
                    // Eine Mauer, die beim Beenden des Spiels noch im Bau war, wird fortgesetzt.
                    startWall(level, v, v.wallRadius, false);
                } else if (day > v.lastDay) {
                    dailyUpdate(level, v, day, season, cfg, rng);
                }
            }
        }
        if (cfg.villageGuards && time % 1200 == 600) {
            for (VillageRegistry.Village v : registry.all()) {
                if (v.wallDone && playerNear(players, v) && !WarService.atWar(v.id)) {
                    Guards.ensure(level, v);
                }
            }
        }
        WarService.tick(level, players, time, registry.all(), cfg, rng);
        if (dirty && time % 200 == 0) {
            save();
        }
    }

    private static void discover(ServerLevel level, List<ServerPlayer> players, long time) {
        for (ServerPlayer player : players) {
            for (BlockPos bell : VillageScan.findBells(level, player)) {
                if (registry.hasVillageWithin(bell.getX(), bell.getZ(), 32)) {
                    continue;
                }
                int style = VillageScan.detectStyle(level, bell.getX(), bell.getZ());
                VillageRegistry.Village v = registry.add(bell.getX(), bell.getY(), bell.getZ(),
                        time / Season.TICKS_PER_DAY, style);
                dirty = true;
                Mathcraft.LOGGER.info("Dorf {} gefunden bei {} {} {}", v.id, v.x, v.y, v.z);
            }
        }
    }

    private static boolean playerNear(List<ServerPlayer> players, VillageRegistry.Village v) {
        for (ServerPlayer p : players) {
            if (Math.max(Math.abs(p.getBlockX() - v.x), Math.abs(p.getBlockZ() - v.z)) <= ACTIVE_DISTANCE) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ Ein Spieltag

    /** Rechnet einen Tag für ein Dorf. Gibt false zurück, wenn das Gebiet nicht ganz geladen war. */
    private static boolean dailyUpdate(ServerLevel level, VillageRegistry.Village v, long day, Season season,
                                       MathcraftConfig cfg, RandomGenerator rng) {
        VillageScan.Scan scan = VillageScan.scan(level, v.x, v.y, v.z);
        if (!scan.complete()) {
            return false;
        }
        v.lastDay = day;
        dirty = true;
        LAST_BEDS.put(v.id, scan.beds());

        VillageGrowth.Tier tier = VillageGrowth.tier(scan.beds(), cfg.villageWallMinBeds);
        if (tier.ordinal() > v.tier) {
            broadcast(level, "Das Dorf bei " + v.x + ", " + v.z + " ist gewachsen: jetzt ein " + tier.germanName() + " ("
                    + scan.beds() + " Betten).");
        }
        v.tier = tier.ordinal();

        VillageGrowth.Params params = VillageGrowth.Params.defaults(cfg.villageMaxHouses);
        VillageGrowth.Result r = VillageGrowth.day(params, season, cfg.villageSpeed, scan.beds(), scan.villagers(),
                v.houses, v.prosperity, rng);
        v.prosperity = r.prosperity();
        spawnImmigrants(level, v, r.immigrants(), rng);
        if (r.buildHouse() && !startHouse(level, v)) {
            v.prosperity += VillageGrowth.houseCost(params, v.houses);
        }
        if (cfg.villageWall && !v.wallDone && v.wallRadius == 0 && tier == VillageGrowth.Tier.STADT) {
            startWall(level, v, WallPlan.radiusFor(scan.farthestBed()), true);
        }
        return true;
    }

    private static void spawnImmigrants(ServerLevel level, VillageRegistry.Village v, int count, RandomGenerator rng) {
        for (int i = 0; i < count; i++) {
            int x = v.x + rng.nextInt(7) - 3;
            int z = v.z + rng.nextInt(7) - 3;
            if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
                continue;
            }
            Villager villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (villager == null) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            villager.setPos(x + 0.5, y, z + 0.5);
            level.addFreshEntity(villager);
        }
    }

    // ------------------------------------------------------------------ Bauen

    /** Plant das nächste Haus auf dem nächsten freien Bauplatz. Gibt false zurück, wenn es keinen gibt. */
    private static boolean startHouse(ServerLevel level, VillageRegistry.Village v) {
        MathcraftConfig cfg = Mathcraft.config;
        if (v.houses >= cfg.villageMaxHouses) {
            return false;
        }
        int limit = VillageLayout.OPEN_RADIUS;
        if (v.wallRadius > 0) {
            limit = Math.min(limit, VillageLayout.centreLimitInsideWall(v.wallRadius));
        }
        List<VillageLayout.Plot> plots = VillageLayout.plots(VillageLayout.OPEN_RADIUS);
        Palette palette = new Palette(v.style);
        int rejected = 0;
        while (v.nextPlot < plots.size() && rejected < 12) {
            VillageLayout.Plot plot = plots.get(v.nextPlot);
            if (plot.distance() > limit) {
                v.nextPlot++;
                dirty = true;
                continue;
            }
            Optional<List<BuildQueue.Placement>> plan = HouseBuilder.plan(level, v, plot, palette);
            if (plan.isEmpty()) {
                v.nextPlot++;
                rejected++;
                dirty = true;
                continue;
            }
            int plotIndex = plot.index();
            QUEUE.add(new BuildQueue.Task(v.id, plan.get(), ok -> {
                if (ok) {
                    v.houses++;
                    v.nextPlot = plotIndex + 1;
                    dirty = true;
                }
            }));
            return true;
        }
        return false;
    }

    /** Plant die Stadtmauer mit diesem Radius. Gibt false zurück, wenn das Gebiet noch nicht ganz geladen ist. */
    private static boolean startWall(ServerLevel level, VillageRegistry.Village v, int radius, boolean announce) {
        Optional<List<BuildQueue.Placement>> plan = WallBuilder.plan(level, v, radius, new Palette(v.style));
        if (plan.isEmpty()) {
            return false;
        }
        v.wallRadius = radius;
        v.wallDone = false;
        dirty = true;
        if (announce) {
            broadcast(level, "Die Stadt bei " + v.x + ", " + v.z + " baut eine Stadtmauer.");
        }
        QUEUE.add(new BuildQueue.Task(v.id, plan.get(), ok -> {
            if (ok) {
                v.wallDone = true;
                broadcast(level, "Die Stadtmauer bei " + v.x + ", " + v.z + " ist fertig.");
            } else {
                v.wallRadius = 0;
            }
            dirty = true;
        }));
        return true;
    }

    private static void broadcast(ServerLevel level, String text) {
        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal(text), false);
    }

    // ------------------------------------------------------------------ Für Händler und Befehle

    /** Größenstufe (0 Weiler, 1 Dorf, 2 Stadt) des nächsten bekannten Dorfes, 0 wenn keines in der Nähe ist. */
    public static int tierNear(ServerLevel level, BlockPos pos) {
        VillageRegistry.Village v = registry.nearest(pos.getX(), pos.getZ(), LOOKUP_DISTANCE);
        return v == null ? 0 : v.tier;
    }

    /** Gibt es ein bekanntes Dorf in diesem Umkreis? */
    static boolean hasVillageWithin(int x, int z, int within) {
        return registry.hasVillageWithin(x, z, within);
    }

    /** Das nächste Dorf zu einem Punkt (bis 160 Blöcke) oder null. */
    public static VillageRegistry.Village nearest(BlockPos pos) {
        return registry.nearest(pos.getX(), pos.getZ(), LOOKUP_DISTANCE);
    }

    /** Zustand eines Dorfes als Textzeilen für /mathcraft village. */
    public static List<String> describe(ServerLevel level, VillageRegistry.Village v, MathcraftConfig cfg) {
        List<String> lines = new ArrayList<>();
        VillageScan.Scan scan = VillageScan.scan(level, v.x, v.y, v.z);
        lines.add("Dorf " + v.id + " bei " + v.x + ", " + v.y + ", " + v.z + " (Baustil: "
                + VillageRegistry.styleName(v.style) + ")");
        if (scan.complete()) {
            LAST_BEDS.put(v.id, scan.beds());
            VillageGrowth.Tier tier = VillageGrowth.tier(scan.beds(), cfg.villageWallMinBeds);
            lines.add(tier.germanName() + ": " + scan.villagers() + " Bewohner, " + scan.beds() + " Betten (Stadt ab "
                    + Math.max(VillageGrowth.MIN_CITY_BEDS, cfg.villageWallMinBeds) + ")");
        } else {
            lines.add("Das Gebiet ist nicht ganz geladen, deshalb fehlen Zahlen zu Bewohnern und Betten.");
        }
        VillageGrowth.Params params = VillageGrowth.Params.defaults(cfg.villageMaxHouses);
        lines.add(String.format(java.util.Locale.GERMANY, "Gebaute Häuser: %d von höchstens %d, Wohlstand %.1f, nächstes Haus kostet %.1f",
                v.houses, cfg.villageMaxHouses, v.prosperity, VillageGrowth.houseCost(params, v.houses)));
        if (v.wallDone) {
            lines.add("Stadtmauer: fertig (Radius " + v.wallRadius + ")");
            if (scan.complete()) {
                int pairs = VillageGrowth.pairsWanted(scan.villagers());
                lines.add("Wächter: " + pairs + " Ritter, " + pairs + " Bogenschützen, Hauptleute: "
                        + VillageGrowth.captainsWanted(scan.villagers()));
            }
        } else if (v.wallRadius > 0) {
            lines.add("Stadtmauer: im Bau (Radius " + v.wallRadius + ")");
        } else {
            lines.add("Stadtmauer: noch keine");
        }
        if (QUEUE.isBusy(v.id)) {
            lines.add("Es wird gerade gebaut.");
        }
        return lines;
    }

    /** Baut sofort das nächste Haus (für den Befehl). Kostet keinen Wohlstand. */
    public static String growNow(ServerLevel level, VillageRegistry.Village v) {
        if (QUEUE.isBusy(v.id)) {
            return "Hier wird schon gebaut.";
        }
        return startHouse(level, v) ? "Ein neues Haus wird gebaut." : "Kein freier Bauplatz oder das Haus-Limit ist erreicht.";
    }

    /** Baut sofort die Stadtmauer, auch wenn das Dorf noch kleiner ist (für den Befehl). */
    public static String wallNow(ServerLevel level, VillageRegistry.Village v) {
        if (v.wallDone) {
            return "Die Stadtmauer steht schon.";
        }
        if (QUEUE.isBusy(v.id)) {
            return "Hier wird schon gebaut.";
        }
        VillageScan.Scan scan = VillageScan.scan(level, v.x, v.y, v.z);
        int radius = v.wallRadius > 0 ? v.wallRadius : WallPlan.radiusFor(scan.farthestBed());
        return startWall(level, v, radius, true)
                ? "Die Stadtmauer wird gebaut (Radius " + radius + ")."
                : "Das Gebiet um die Mauer ist noch nicht ganz geladen. Bleib in der Mitte des Dorfes stehen und warte kurz.";
    }

    /** Beginnt sofort einen Krieg gegen dieses Dorf (für den Befehl). */
    public static String warNow(ServerLevel level, VillageRegistry.Village v, MathcraftConfig cfg) {
        return WarService.startNow(level, v, registry.all(), cfg.warDistance);
    }

    /** Rechnet sofort einen weiteren Tag Wachstum (für den Befehl). */
    public static String dayNow(ServerLevel level, VillageRegistry.Village v, Season season, MathcraftConfig cfg,
                                RandomGenerator rng) {
        if (QUEUE.isBusy(v.id)) {
            return "Hier wird gerade gebaut.";
        }
        boolean ok = dailyUpdate(level, v, level.getGameTime() / Season.TICKS_PER_DAY, season, cfg, rng);
        return ok ? "Ein Tag Wachstum ist gerechnet." : "Das Gebiet ist nicht ganz geladen. Bleib in der Dorfmitte stehen.";
    }
}
