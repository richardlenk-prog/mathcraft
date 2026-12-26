package dev.mathcraft.village;

import dev.mathcraft.world.GameTags;
import dev.mathcraft.Mathcraft;
import dev.mathcraft.config.MathcraftConfig;
import dev.mathcraft.model.HamletPlan;
import dev.mathcraft.model.HamletRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Baut Weiler auf dem Land, sobald ein Spieler in die Nähe kommt. Gebaut wird nur auf freiem, natürlichem Boden
 * und weit weg von Dörfern. Welche Regionen erledigt sind, steht in {@code mathcraft_hamlets.txt} im Weltordner.
 */
public final class HamletService {
    private HamletService() {
    }

    private static final int BUILD_PER_TICK = 120;
    /** So nah muss ein Spieler der Stelle sein, damit gebaut wird ... */
    private static final int MAX_PLAYER_DISTANCE = 128;
    /** ... aber nicht so nah, dass ihm ein Haus auf den Kopf gesetzt wird. */
    private static final int MIN_PLAYER_DISTANCE = 32;

    private static HamletRegistry registry = new HamletRegistry();
    private static Path file;
    private static final BuildQueue QUEUE = new BuildQueue();

    public static void load(MinecraftServer server) {
        registry = new HamletRegistry();
        QUEUE.clear();
        try {
            file = server.getWorldPath(LevelResource.ROOT).resolve("mathcraft_hamlets.txt");
            if (Files.exists(file)) {
                registry = HamletRegistry.fromText(Files.readString(file, StandardCharsets.UTF_8));
            }
        } catch (IOException | RuntimeException e) {
            Mathcraft.LOGGER.warn("Weiler konnten nicht geladen werden: {}", e.toString());
        }
    }

    public static void save() {
        if (file == null) {
            return;
        }
        try {
            Files.writeString(file, registry.toText(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Mathcraft.LOGGER.warn("Weiler konnten nicht gespeichert werden: {}", e.toString());
        }
    }

    public static void reset() {
        registry = new HamletRegistry();
        file = null;
        QUEUE.clear();
    }

    public static void tick(ServerLevel level, List<ServerPlayer> players, long time, MathcraftConfig cfg) {
        QUEUE.process(level, BUILD_PER_TICK);
        if (!cfg.hamletsEnabled || time % 100 != 75 || !QUEUE.isEmpty()) {
            return;
        }
        long seed = level.getSeed();
        for (ServerPlayer player : players) {
            int prx = Math.floorDiv(player.getBlockX(), HamletPlan.REGION);
            int prz = Math.floorDiv(player.getBlockZ(), HamletPlan.REGION);
            for (int rx = prx - 1; rx <= prx + 1; rx++) {
                for (int rz = prz - 1; rz <= prz + 1; rz++) {
                    if (registry.get(rx, rz) == null && HamletPlan.hasHamlet(seed, rx, rz, cfg.hamletChance)
                            && tryRegion(level, players, seed, rx, rz)) {
                        return;
                    }
                }
            }
        }
    }

    /** Probiert die möglichen Stellen einer Region. Gibt true zurück, wenn jetzt gebaut wird. */
    private static boolean tryRegion(ServerLevel level, List<ServerPlayer> players, long seed, int rx, int rz) {
        boolean allChecked = true;
        for (int i = 0; i < HamletPlan.CANDIDATES; i++) {
            HamletPlan.Site site = HamletPlan.candidate(seed, rx, rz, i).orElseThrow();
            int closest = Integer.MAX_VALUE;
            for (ServerPlayer p : players) {
                closest = Math.min(closest,
                        Math.max(Math.abs(p.getBlockX() - site.x()), Math.abs(p.getBlockZ() - site.z())));
            }
            if (closest > MAX_PLAYER_DISTANCE || closest < MIN_PLAYER_DISTANCE || !loaded(level, site.x(), site.z())) {
                allChecked = false;
                continue;
            }
            if (nearVillage(level, site.x(), site.z())) {
                continue;
            }
            if (build(level, site.x(), site.z(), seed ^ (site.x() * 31L + site.z()))) {
                registry.built(rx, rz, site.x(), site.z());
                save();
                return true;
            }
        }
        if (allChecked) {
            registry.none(rx, rz);
            save();
        }
        return false;
    }

    private static boolean loaded(ServerLevel level, int cx, int cz) {
        int h = HamletPlan.HALF_SIZE;
        for (int x = -h; x <= h + 15; x += 16) {
            for (int z = -h; z <= h + 15; z += 16) {
                if (!level.hasChunkAt(new BlockPos(cx + Math.min(x, h), 64, cz + Math.min(z, h)))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean nearVillage(ServerLevel level, int x, int z) {
        if (VillageService.hasVillageWithin(x, z, HamletPlan.VILLAGE_DISTANCE)) {
            return true;
        }
        for (BlockPos bell : VillageScan.findBells(level, x, z)) {
            if (Math.max(Math.abs(bell.getX() - x), Math.abs(bell.getZ() - z)) <= HamletPlan.VILLAGE_DISTANCE) {
                return true;
            }
        }
        return false;
    }

    /** Plant den Weiler. Nötig sind mindestens zwei Höfe und ein Feld, sonst wird nichts gebaut. */
    private static boolean build(ServerLevel level, int cx, int cz, long seed) {
        Palette palette = new Palette(VillageScan.detectStyle(level, cx, cz));
        List<BuildQueue.Placement> all = new ArrayList<>();
        List<BlockPos> homes = new ArrayList<>();
        List<BlockPos> pens = new ArrayList<>();
        List<HamletPlan.Part> done = new ArrayList<>();
        int fields = 0;
        for (HamletPlan.Part planned : HamletPlan.parts(seed)) {
            // Passt der vorgesehene Platz nicht, wird in der Nähe weitergesucht.
            HamletPlan.Part part = fit(level, cx, cz, planned, done);
            if (part == null) {
                continue;
            }
            int x = cx + part.dx();
            int z = cz + part.dz();
            int g = flatGround(level, x, z, part.reach());
            if (part.kind() == HamletPlan.Kind.HOUSE) {
                // Arbeitsblock 0 ist der Komposter: Die Bewohner werden Bauern.
                Optional<List<BuildQueue.Placement>> house = HouseBuilder.plan(level, x, z, part.facing(), 0, palette);
                if (house.isEmpty()) {
                    continue;
                }
                all.addAll(house.get());
                homes.add(new BlockPos(x, g, z));
            } else {
                all.addAll(planPart(level, part, x, g, z, seed, palette));
                if (part.kind() == HamletPlan.Kind.FIELD) {
                    fields++;
                } else if (part.kind() == HamletPlan.Kind.PEN) {
                    pens.add(new BlockPos(x, g, z));
                }
            }
            done.add(part);
        }
        if (homes.size() < 2 || fields < 1) {
            return false;
        }
        all.addAll(paths(level, cx, cz, done, palette));
        // Stabil sortiert: von unten nach oben, Wasser zuletzt in seiner Höhe, damit es nicht ausläuft.
        all.sort(Comparator.comparingInt((BuildQueue.Placement p) -> p.pos().getY())
                .thenComparingInt(p -> p.state().getFluidState().isEmpty() ? 0 : 1));
        QUEUE.add(new BuildQueue.Task(-1, all, ok -> {
            for (BlockPos home : homes) {
                spawn(level, home);
                spawn(level, home);
            }
            for (BlockPos pen : pens) {
                spawnAnimals(level, pen);
            }
        }));
        Mathcraft.LOGGER.info("Mathcraft: Weiler mit {} Höfen bei {} {}", homes.size(), cx, cz);
        return true;
    }

    private static final int[][] SHIFTS = {{0, 0}, {5, 0}, {-5, 0}, {0, 5}, {0, -5}, {8, 8}, {-8, 8}, {8, -8},
            {-8, -8}, {12, 0}, {-12, 0}, {0, 12}, {0, -12}};

    /** Der Teil an seinem Platz oder leicht verschoben, ohne andere Teile zu schneiden; sonst {@code null}. */
    private static HamletPlan.Part fit(ServerLevel level, int cx, int cz, HamletPlan.Part part,
                                       List<HamletPlan.Part> done) {
        for (int[] shift : SHIFTS) {
            HamletPlan.Part moved = new HamletPlan.Part(part.kind(), part.dx() + shift[0], part.dz() + shift[1],
                    part.facing());
            int[] r = moved.reach();
            boolean overlaps = false;
            for (HamletPlan.Part other : done) {
                int[] o = other.reach();
                overlaps |= Math.abs(moved.dx() - other.dx()) <= r[0] + o[0]
                        && Math.abs(moved.dz() - other.dz()) <= r[1] + o[1];
            }
            if (overlaps || flatGround(level, cx + moved.dx(), cz + moved.dz(), r) == Integer.MIN_VALUE) {
                continue;
            }
            if (moved.kind() == HamletPlan.Kind.HOUSE && HouseBuilder.plan(level, cx + moved.dx(), cz + moved.dz(),
                    moved.facing(), 0, new Palette(0)).isEmpty()) {
                continue;
            }
            return moved;
        }
        return null;
    }

    /** Die Bodenhöhe, wenn der ganze Platz eben, trocken und unberührt ist, sonst {@code Integer.MIN_VALUE}. */
    private static int flatGround(ServerLevel level, int cx, int cz, int[] reach) {
        List<Integer> heights = new ArrayList<>();
        for (int x = cx - reach[0]; x <= cx + reach[0]; x++) {
            for (int z = cz - reach[1]; z <= cz + reach[1]; z++) {
                if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
                    return Integer.MIN_VALUE;
                }
                int h = Terrain.dryGround(level, x, z);
                if (h == Integer.MIN_VALUE || !HouseBuilder.isNatural(level.getBlockState(new BlockPos(x, h - 1, z)))) {
                    return Integer.MIN_VALUE;
                }
                heights.add(h);
            }
        }
        heights.sort(null);
        if (heights.get(heights.size() - 1) - heights.get(0) > 3) {
            return Integer.MIN_VALUE;
        }
        return heights.get(heights.size() / 2);
    }

    private static List<BuildQueue.Placement> planPart(ServerLevel level, HamletPlan.Part part, int cx, int g, int cz,
                                                       long seed, Palette palette) {
        List<BuildQueue.Placement> out = new ArrayList<>();
        int[] reach = part.reach();
        Set<BlockPos> felled = new HashSet<>();
        Terrain.fell(level, cx - reach[0], cz - reach[1], cx + reach[0], cz + reach[1], g, g + 6, felled);
        for (BlockPos log : felled) {
            out.add(new BuildQueue.Placement(log, palette.air()));
        }
        List<HamletPlan.Cell> cells = HamletPlan.cells(part, seed);
        Set<String> fences = new HashSet<>();
        for (HamletPlan.Cell c : cells) {
            if (c.mat() == HamletPlan.Mat.FENCE || c.mat() == HamletPlan.Mat.GATE) {
                fences.add(c.dx() + "," + c.dy() + "," + c.dz());
            }
        }
        for (int x = -reach[0]; x <= reach[0]; x++) {
            for (int z = -reach[1]; z <= reach[1]; z++) {
                for (int y = 0; y <= 5; y++) {
                    BlockPos pos = new BlockPos(cx + x, g + y, cz + z);
                    if (!level.getBlockState(pos).isAir()) {
                        out.add(new BuildQueue.Placement(pos, palette.air()));
                    }
                }
                // Senken darunter auffüllen
                int h = Terrain.dryGround(level, cx + x, cz + z);
                for (int y = h; h != Integer.MIN_VALUE && y < g; y++) {
                    out.add(new BuildQueue.Placement(new BlockPos(cx + x, y, cz + z), palette.foundationFill()));
                }
            }
        }
        for (HamletPlan.Cell c : cells) {
            boolean[] links = {
                    fences.contains(c.dx() + "," + c.dy() + "," + (c.dz() - 1)),
                    fences.contains((c.dx() + 1) + "," + c.dy() + "," + c.dz()),
                    fences.contains(c.dx() + "," + c.dy() + "," + (c.dz() + 1)),
                    fences.contains((c.dx() - 1) + "," + c.dy() + "," + c.dz())
            };
            out.add(new BuildQueue.Placement(new BlockPos(cx + c.dx(), g + c.dy(), cz + c.dz()),
                    palette.hamlet(c, links)));
        }
        return out;
    }

    /** Trampelpfade vom Brunnen zu den Höfen und zur Scheune, nur auf Erde und nicht durch Gebautes. */
    private static List<BuildQueue.Placement> paths(ServerLevel level, int cx, int cz, List<HamletPlan.Part> parts,
                                                    Palette palette) {
        List<BuildQueue.Placement> out = new ArrayList<>();
        for (HamletPlan.Part part : parts) {
            if (part.kind() != HamletPlan.Kind.HOUSE && part.kind() != HamletPlan.Kind.BARN) {
                continue;
            }
            int[] dir = dev.mathcraft.model.HouseBlueprint.vector(part.facing());
            int[] reach = part.reach();
            // Start direkt vor der Tür, erst quer zur Tür, dann zum Brunnen.
            int x = part.dx() + dir[0] * (reach[0] + 1);
            int z = part.dz() + dir[1] * (reach[1] + 1);
            boolean xFirst = dir[0] == 0;
            for (int step = 0; step < 80 && (Math.abs(x) > 2 || Math.abs(z) > 2); step++) {
                if (!inside(parts, x, z)) {
                    int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + x, cz + z);
                    BlockPos ground = new BlockPos(cx + x, h - 1, cz + z);
                    if (GameTags.isSoil(level.getBlockState(ground))) {
                        BlockPos above = ground.above();
                        if (!level.getBlockState(above).isAir()) {
                            out.add(new BuildQueue.Placement(above, palette.air()));
                        }
                        out.add(new BuildQueue.Placement(ground, palette.path()));
                    }
                }
                boolean moveX = xFirst ? x != 0 : z == 0;
                if (moveX) {
                    x -= Integer.signum(x);
                } else {
                    z -= Integer.signum(z);
                }
            }
        }
        return out;
    }

    private static boolean inside(List<HamletPlan.Part> parts, int x, int z) {
        for (HamletPlan.Part p : parts) {
            int[] r = p.reach();
            if (Math.abs(x - p.dx()) <= r[0] && Math.abs(z - p.dz()) <= r[1]) {
                return true;
            }
        }
        return false;
    }

    private static void spawn(ServerLevel level, BlockPos home) {
        if (!level.hasChunkAt(home)) {
            return;
        }
        Villager villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (villager != null) {
            villager.setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            level.addFreshEntity(villager);
        }
    }

    private static void spawnAnimals(ServerLevel level, BlockPos pen) {
        if (!level.hasChunkAt(pen)) {
            return;
        }
        var type = switch (Math.floorMod(pen.getX() + pen.getZ(), 4)) {
            case 0 -> EntityTypes.SHEEP;
            case 1 -> EntityTypes.COW;
            case 2 -> EntityTypes.PIG;
            default -> EntityTypes.CHICKEN;
        };
        for (int i = 0; i < 3; i++) {
            var animal = type.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (animal != null) {
                animal.setPos(pen.getX() - 1 + i + 0.5, pen.getY(), pen.getZ() + 0.5);
                level.addFreshEntity(animal);
            }
        }
    }

    // ------------------------------------------------------------------ Befehle

    public static String describe(BlockPos pos) {
        HamletRegistry.Entry e = registry.nearest(pos.getX(), pos.getZ());
        if (e == null) {
            return "Noch kein Weiler bekannt. Sie entstehen abseits der Dörfer, wenn du durchs Land ziehst.";
        }
        return "Nächster Weiler bei " + e.x() + ", " + e.z() + " (" + Math.round(Math.hypot(e.x() - pos.getX(),
                e.z() - pos.getZ())) + " Blöcke entfernt).";
    }

    /** Baut zum Ausprobieren sofort einen Weiler 40 Blöcke nördlich. */
    public static String buildHere(ServerLevel level, BlockPos pos) {
        if (!QUEUE.isEmpty()) {
            return "Gerade wird schon ein Weiler gebaut.";
        }
        int x = pos.getX();
        int z = pos.getZ() - 40;
        if (!loaded(level, x, z)) {
            return "Das Gebiet ist noch nicht ganz geladen.";
        }
        if (!build(level, x, z, level.getGameTime())) {
            return "Hier ist kein Platz: gebraucht wird freies, flaches, unberührtes Land.";
        }
        registry.built(Math.floorDiv(x, HamletPlan.REGION), Math.floorDiv(z, HamletPlan.REGION), x, z);
        save();
        return "Ein Weiler entsteht nördlich von dir bei " + x + ", " + z + ".";
    }
}
