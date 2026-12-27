package dev.mathcraft.village;

import dev.mathcraft.Mathcraft;
import dev.mathcraft.config.MathcraftConfig;
import dev.mathcraft.model.RuinPlan;
import dev.mathcraft.model.RuinRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Baut zerstörte Türme, Festungen und Burgen in die Wildnis und weckt den Wächter im Verlies. */
public final class RuinService {
    private RuinService() {
    }

    private static final int BUILD_PER_TICK = 500;
    private static final int MAX_PLAYER_DISTANCE = 140;
    private static final int MIN_PLAYER_DISTANCE = 48;
    private static final int ATTEMPTS = 4;

    private static RuinRegistry registry = new RuinRegistry();
    private static Path file;
    private static final BuildQueue QUEUE = new BuildQueue();

    public static void load(MinecraftServer server) {
        registry = new RuinRegistry();
        QUEUE.clear();
        try {
            file = server.getWorldPath(LevelResource.ROOT).resolve("mathcraft_ruins.txt");
            if (Files.exists(file)) {
                registry = RuinRegistry.fromText(Files.readString(file, StandardCharsets.UTF_8));
            }
        } catch (IOException | RuntimeException e) {
            Mathcraft.LOGGER.warn("Ruinen konnten nicht geladen werden: {}", e.toString());
        }
    }

    public static void save() {
        if (file == null) {
            return;
        }
        try {
            Files.writeString(file, registry.toText(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Mathcraft.LOGGER.warn("Ruinen konnten nicht gespeichert werden: {}", e.toString());
        }
    }

    public static void reset() {
        registry = new RuinRegistry();
        file = null;
        QUEUE.clear();
    }

    public static void tick(ServerLevel level, List<ServerPlayer> players, long time, MathcraftConfig cfg) {
        QUEUE.process(level, BUILD_PER_TICK);
        if (time % 40 == 7) {
            wardens(level, players, cfg);
        }
        if (!cfg.ruinsEnabled || time % 100 != 25 || !QUEUE.isEmpty()) {
            return;
        }
        long seed = level.getSeed();
        for (ServerPlayer player : players) {
            int prx = Math.floorDiv(player.getBlockX(), RuinPlan.REGION);
            int prz = Math.floorDiv(player.getBlockZ(), RuinPlan.REGION);
            for (int rx = prx - 1; rx <= prx + 1; rx++) {
                for (int rz = prz - 1; rz <= prz + 1; rz++) {
                    if (registry.done(rx, rz)) {
                        continue;
                    }
                    for (int i = 0; i < ATTEMPTS; i++) {
                        int[] site = RuinPlan.site(seed, rx, rz, cfg.ruinChance, i);
                        if (site == null) {
                            break;
                        }
                        int distance = Math.max(Math.abs(player.getBlockX() - site[0]),
                                Math.abs(player.getBlockZ() - site[1]));
                        if (distance > MAX_PLAYER_DISTANCE || distance < MIN_PLAYER_DISTANCE) {
                            continue;
                        }
                        RuinPlan.Kind kind = RuinPlan.kindFor(seed, rx, rz);
                        if (build(level, kind, site[0], site[1], seed ^ (site[0] * 31L + site[1]))) {
                            return;
                        }
                    }
                }
            }
        }
    }

    /** Baut eine Ruine, wenn das Gelände passt. */
    private static boolean build(ServerLevel level, RuinPlan.Kind kind, int cx, int cz, long seed) {
        int h = kind.half;
        for (int x = cx - h; x <= cx + h + 15; x += 16) {
            for (int z = cz - h; z <= cz + h + 15; z += 16) {
                if (!level.hasChunkAt(new BlockPos(Math.min(x, cx + h), 64, Math.min(z, cz + h)))) {
                    return false;
                }
            }
        }
        if (VillageService.hasVillageWithin(cx, cz, RuinPlan.VILLAGE_DISTANCE)) {
            return false;
        }
        // Gelände: überwiegend trocken, natürlich und nicht zu steil.
        List<Integer> heights = new ArrayList<>();
        int wet = 0;
        int total = 0;
        for (int x = cx - h; x <= cx + h; x += 2) {
            for (int z = cz - h; z <= cz + h; z += 2) {
                total++;
                int g = Terrain.dryGround(level, x, z);
                if (g == Integer.MIN_VALUE) {
                    wet++;
                } else if (HouseBuilder.isNatural(level.getBlockState(new BlockPos(x, g - 1, z)))) {
                    heights.add(g);
                } else {
                    return false;
                }
            }
        }
        if (heights.isEmpty() || wet * 8 > total) {
            return false;
        }
        heights.sort(null);
        if (heights.get(heights.size() * 9 / 10) - heights.get(heights.size() / 10) > 9) {
            return false;
        }
        int g = heights.get(heights.size() / 2);

        RuinPlan.Design design = RuinPlan.design(kind, seed);
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        Set<BlockPos> felled = new HashSet<>();
        if (!Terrain.fell(level, cx - h, cz - h, cx + h, cz + h, g - 2, g + 20, felled)) {
            return false;
        }
        for (BlockPos log : felled) {
            blocks.put(log, Blocks.AIR.defaultBlockState());
        }
        // Platz freiräumen und Senken unter dem Hof auffüllen
        for (int x = cx - h; x <= cx + h; x++) {
            for (int z = cz - h; z <= cz + h; z++) {
                for (int y = g; y <= g + 16; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!level.getBlockState(p).isAir()) {
                        blocks.put(p, Blocks.AIR.defaultBlockState());
                    }
                }
                int bottom = Terrain.dryGround(level, x, z);
                if (bottom == Integer.MIN_VALUE) {
                    bottom = g - 4;
                }
                for (int y = Math.max(bottom, g - 10); y < g; y++) {
                    blocks.put(new BlockPos(x, y, z), Blocks.COBBLESTONE.defaultBlockState());
                }
            }
        }
        List<RuinPlan.Cell> special = new ArrayList<>();
        // In sehr tiefen Welten (zum Beispiel Flachland) ist unter der Burg kein Platz für das Verlies.
        boolean deepEnough = g - 12 >= level.dimensionType().minY();
        for (RuinPlan.Cell c : design.cells()) {
            if (!deepEnough && c.dy() < -1) {
                continue;
            }
            BlockPos p = new BlockPos(cx + c.dx(), g + c.dy(), cz + c.dz());
            blocks.put(p, state(c, p));
            if (c.mat() == RuinPlan.Mat.CHEST_RUIN || c.mat() == RuinPlan.Mat.CHEST_CASTLE
                    || c.mat() == RuinPlan.Mat.CHEST_TREASURE || c.mat() == RuinPlan.Mat.SPAWNER) {
                special.add(c);
            }
        }
        List<BuildQueue.Placement> all = new ArrayList<>();
        blocks.forEach((p, s) -> all.add(new BuildQueue.Placement(p, s)));
        all.sort(Comparator.comparingInt(p -> p.pos().getY()));

        QUEUE.add(new BuildQueue.Task(-1, all, ok -> {
            for (RuinPlan.Cell c : special) {
                fill(level, c, new BlockPos(cx + c.dx(), g + c.dy(), cz + c.dz()), seed);
            }
            for (RuinPlan.Spot spot : design.zombies()) {
                zombie(level, new BlockPos(cx + spot.dx(), g + spot.dy(), cz + spot.dz()));
            }
        }));
        registry.add(Math.floorDiv(cx, RuinPlan.REGION), Math.floorDiv(cz, RuinPlan.REGION), kind.ordinal(), cx, g, cz);
        save();
        Mathcraft.LOGGER.info("Mathcraft: {} bei {} {} {}", kind.germanName, cx, g, cz);
        return true;
    }

    /** Die Blöcke der Ruine. Moos und Risse verteilen sich nach der Position. */
    private static BlockState state(RuinPlan.Cell c, BlockPos p) {
        int mix = Math.floorMod(p.getX() * 7 + p.getY() * 13 + p.getZ() * 29 + p.getX() * p.getZ(), 10);
        Block block = switch (c.mat()) {
            case WALL -> mix < 4 ? Blocks.STONE_BRICKS : mix < 6 ? Blocks.MOSSY_STONE_BRICKS
                    : mix < 8 ? Blocks.CRACKED_STONE_BRICKS : mix < 9 ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE;
            case FLOOR -> mix < 5 ? Blocks.COBBLESTONE : mix < 8 ? Blocks.MOSSY_COBBLESTONE : Blocks.GRAVEL;
            case PLANKS -> Blocks.DARK_OAK_PLANKS;
            case PILLAR -> Blocks.POLISHED_ANDESITE;
            case RUBBLE -> mix < 5 ? Blocks.COBBLESTONE_SLAB : mix < 8 ? Blocks.MOSSY_COBBLESTONE_SLAB : Blocks.MOSSY_COBBLESTONE;
            case COBWEB -> Blocks.COBWEB;
            case LANTERN -> Blocks.LANTERN;
            case SOUL_LANTERN -> Blocks.SOUL_LANTERN;
            case IRON_BARS -> Blocks.IRON_BARS;
            case BOOKSHELF -> Blocks.BOOKSHELF;
            case AIR -> Blocks.AIR;
            case LADDER -> Blocks.LADDER;
            case CHEST_RUIN, CHEST_CASTLE, CHEST_TREASURE -> Blocks.CHEST;
            case SPAWNER -> Blocks.SPAWNER;
            case DEEP_WALL -> mix < 6 ? Blocks.DEEPSLATE_BRICKS : mix < 8 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_TILES;
            case DEEP_FLOOR -> Blocks.DEEPSLATE_TILES;
            case SCULK -> Blocks.SCULK;
        };
        BlockState s = block.defaultBlockState();
        Direction facing = Palette.direction(c.facing());
        if (block == Blocks.LADDER) {
            s = s.setValue(LadderBlock.FACING, facing);
        } else if (block == Blocks.CHEST) {
            s = s.setValue(ChestBlock.FACING, facing);
        } else if (block == Blocks.IRON_BARS) {
            // In der Mauer verbunden mit beiden Seiten
            boolean alongX = c.dz() != 0 && Math.abs(c.dz()) >= Math.abs(c.dx());
            s = s.setValue(IronBarsBlock.EAST, alongX).setValue(IronBarsBlock.WEST, alongX)
                    .setValue(IronBarsBlock.NORTH, !alongX).setValue(IronBarsBlock.SOUTH, !alongX);
        } else if (c.mat() == RuinPlan.Mat.SOUL_LANTERN) {
            s = s.setValue(LanternBlock.HANGING, false);
        }
        return s;
    }

    private static void fill(ServerLevel level, RuinPlan.Cell c, BlockPos p, long seed) {
        if (!level.hasChunkAt(p)) {
            return;
        }
        if (level.getBlockEntity(p) instanceof SpawnerBlockEntity spawner) {
            spawner.setEntityId(EntityTypes.ZOMBIE, level.getRandom());
            return;
        }
        if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity chest) {
            String name = switch (c.mat()) {
                case CHEST_TREASURE -> "chests/schatzkammer";
                case CHEST_CASTLE -> "chests/burg";
                default -> "chests/ruine";
            };
            ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
                    Identifier.fromNamespaceAndPath(Mathcraft.MOD_ID, name));
            chest.setLootTable(key);
            chest.setLootTableSeed(seed ^ p.asLong());
            chest.setChanged();
        }
    }

    private static void zombie(ServerLevel level, BlockPos p) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !level.hasChunkAt(p)) {
            return;
        }
        var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (zombie == null) {
            return;
        }
        zombie.setPos(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
        // Mit Helm verbrennen sie nicht in der Sonne.
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
        zombie.setPersistenceRequired();
        level.addFreshEntity(zombie);
    }

    /** Im Verlies einer Burg erscheint ein Warden, sobald jemand hinabsteigt. Er gräbt sich nicht wieder ein. */
    private static void wardens(ServerLevel level, List<ServerPlayer> players, MathcraftConfig cfg) {
        for (RuinRegistry.Entry e : registry.all()) {
            if (e.kind != RuinPlan.Kind.CASTLE.ordinal()) {
                continue;
            }
            AABB vault = new AABB(e.x - 9, e.y - 11, e.z - 10, e.x + 10, e.y - 3, e.z + 7);
            if (e.wardenDone) {
                for (Warden warden : level.getEntitiesOfClass(Warden.class, vault.inflate(6))) {
                    warden.getBrain().setMemoryWithExpiry(MemoryModuleType.DIG_COOLDOWN, Unit.INSTANCE, 1200L);
                }
                continue;
            }
            if (!cfg.wardensEnabled || level.getDifficulty() == Difficulty.PEACEFUL) {
                continue;
            }
            for (ServerPlayer player : players) {
                if (player.isSpectator() || player.isCreative() || !vault.contains(player.position())) {
                    continue;
                }
                Warden warden = EntityTypes.WARDEN.create(level, EntitySpawnReason.TRIGGERED);
                if (warden != null) {
                    warden.setPos(e.x + 0.5, e.y - 9, e.z - 1.5);
                    warden.setPersistenceRequired();
                    warden.getBrain().setMemoryWithExpiry(MemoryModuleType.DIG_COOLDOWN, Unit.INSTANCE, 1200L);
                    level.addFreshEntity(warden);
                    e.wardenDone = true;
                    save();
                }
                break;
            }
        }
    }

    public static String describe(BlockPos pos) {
        RuinRegistry.Entry e = registry.nearest(pos.getX(), pos.getZ());
        if (e == null) {
            return "Noch keine Ruine bekannt. Sie entstehen in der Wildnis, wenn du durchs Land ziehst.";
        }
        return "Nächste Ruine (" + RuinPlan.Kind.values()[e.kind].germanName + ") bei " + e.x + ", " + e.z + " ("
                + Math.round(Math.hypot(e.x - pos.getX(), e.z - pos.getZ())) + " Blöcke entfernt).";
    }

    /** Baut zum Ausprobieren sofort eine Ruine nördlich des Spielers. */
    public static String buildHere(ServerLevel level, BlockPos pos, RuinPlan.Kind kind) {
        if (!QUEUE.isEmpty()) {
            return "Gerade wird schon eine Ruine gebaut.";
        }
        int x = pos.getX();
        int z = pos.getZ() - kind.half - 20;
        if (!build(level, kind, x, z, level.getGameTime())) {
            return "Hier ist kein Platz: gebraucht wird trockenes, nicht zu steiles, unberührtes Land.";
        }
        return "Nördlich von dir entsteht: " + kind.germanName + " bei " + x + ", " + z + ".";
    }
}
