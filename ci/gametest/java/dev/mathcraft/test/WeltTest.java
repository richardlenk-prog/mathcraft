package dev.mathcraft.test;

import dev.mathcraft.Mathcraft;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/** Baut in einer normalen Welt (Hügel, Wasser, Bäume), fotografiert es und zählt typische Baufehler. */
@SuppressWarnings("UnstableApiUsage")
public class WeltTest implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("MATHCRAFT-TEST");

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        Mathcraft.config.hamletsEnabled = false;
        Mathcraft.config.disastersEnabled = false;
        Mathcraft.config.dunesEnabled = false;
        Mathcraft.config.seasonsEnabled = false;
        Mathcraft.config.climateEnabled = false;
        try (TestSingleplayerContext singleplayer = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(creator -> creator.setSeed("20261226")).create()) {
            this.world = singleplayer;
            context.runOnClient(mc -> mc.options.renderDistance().set(8));
            context.waitTicks(100);
            command("gamemode spectator @a");
            command("difficulty peaceful");
            command("time set 6000");
            command("weather clear");
            ruins();
            hamlets();
        }
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private int surface(int x, int z) {
        return world.getServer().computeOnServer(
                s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, x, z));
    }

    private void goTo(int x, int z) {
        command("tp @a " + x + " 180 " + z);
        context.waitTicks(300);
    }

    private void shot(String name, double x, double y, double z, double lx, double ly, double lz) {
        command("time set 6000");
        command("tp @a " + x + " " + y + " " + z + " facing " + lx + " " + ly + " " + lz);
        context.waitTicks(20);
        context.waitTicks(160);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
        LOG.info("Bild {} gemacht", name);
    }

    /** Luftbild schräg von einer Seite und ein zweites von der Gegenseite. */
    private void aerial(String name, int cx, int cz, int dist, int up) {
        int y = surface(cx, cz);
        shot(name + "-a", cx + dist, y + up, cz + dist, cx, y, cz);
        shot(name + "-b", cx - dist, y + up, cz - dist, cx, y, cz);
    }

    /** Stellen an Land (kein Meer, kein Fluss, kein Gebirge), weit auseinander. */
    private java.util.List<BlockPos> landSpots(int count) {
        return world.getServer().computeOnServer(server -> {
            var out = new java.util.ArrayList<BlockPos>();
            for (int i = 0; i < 400 && out.size() < count; i++) {
                BlockPos p = new BlockPos(700 + (i % 20) * 230, 80, 700 + (i / 20) * 230);
                var biome = server.overworld().getBiome(p);
                if (!biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_RIVER) && !biome.is(BiomeTags.IS_MOUNTAIN)) {
                    out.add(p);
                }
            }
            return out;
        });
    }

    private void hamlets() {
        int built = 0;
        int tried = 0;
        for (BlockPos spot : landSpots(8)) {
            int x = spot.getX();
            int z = spot.getZ();
            goTo(x, z + 40);
            tried++;
            Snapshot before = new Snapshot(x, z, 40);
            command("execute positioned " + x + " 80 " + (z + 40) + " run mathcraft hamlet build");
            context.waitTicks(200);
            if (before.changed() < 100) {
                LOG.info("Weiler-Versuch {} {}: kein Platz", x, z);
                continue;
            }
            built++;
            before.report("Weiler " + built);
            if (built <= 3) {
                aerial("weiler" + built, x, z, 24, 28);
            }
        }
        LOG.info("Weiler gebaut: {} von {} Versuchen", built, tried);
    }

    private void ruins() {
        String[] kinds = {"tower", "fort", "castle"};
        int[] halves = {6, 11, 21};
        var spots = landSpots(40);
        int next = 9;
        for (int k = 0; k < 3; k++) {
            boolean done = false;
            for (int i = 0; i < 6 && !done && next < spots.size(); i++, next++) {
                int x = spots.get(next).getX();
                int z = spots.get(next).getZ();
                int from = z + halves[k] + 20;
                goTo(x, from);
                Snapshot before = new Snapshot(x, z, halves[k] + 8);
                command("execute positioned " + x + " 80 " + from + " run mathcraft ruin " + kinds[k]);
                context.waitTicks(300);
                if (before.changed() < 100) {
                    LOG.info("Ruine {} bei {} {}: kein Platz", kinds[k], x, z);
                    continue;
                }
                done = true;
                BlockPos built = dev.mathcraft.village.RuinService.lastBuilt();
                x = built.getX();
                z = built.getZ();
                before.report("Ruine " + kinds[k]);
                aerial("ruine-" + kinds[k], x, z, halves[k] + 10, halves[k] + 18);
                int eye = surface(x, z + halves[k] + 8);
                shot("ruine-" + kinds[k] + "-nah", x + halves[k], eye + 7, z + halves[k] + 10, x, eye, z);
                if (k == 2) {
                    vault(x, z);
                }
            }
            if (!done) {
                LOG.info("Ruine {}: nirgends Platz gefunden", kinds[k]);
            }
        }
    }

    /** Als Spieler ins Verlies der Burg steigen: Dort soll der Warden erscheinen. */
    private void vault(int x, int z) {
        int chest = world.getServer().computeOnServer(server -> {
            for (int y = -50; y < 200; y++) {
                if (server.overworld().getBlockState(new BlockPos(x + 2, y, z - 9)).is(Blocks.CHEST)) {
                    return y;
                }
            }
            return Integer.MIN_VALUE;
        });
        if (chest == Integer.MIN_VALUE) {
            LOG.error("PRUEFUNG Verlies: keine Schatztruhe gefunden");
            return;
        }
        command("effect give @a minecraft:night_vision 1000 0 true");
        command("tp @a " + (x + 5) + " " + (chest + 2) + " " + (z + 3) + " facing " + (x - 2) + " " + chest + " " + (z - 8));
        context.waitTicks(100);
        context.takeScreenshot(TestScreenshotOptions.of("verlies").withSize(1280, 720));
        command("difficulty normal");
        command("tp @a " + x + ".5 " + chest + " " + (z + 2) + ".5");
        command("effect give @a minecraft:resistance 100 4 true");
        command("gamemode survival @a");
        context.waitTicks(60);
        command("gamemode spectator @a");
        world.getServer().runOnServer(server -> LOG.info("PRUEFUNG Warden im Verlies: {}", server.overworld()
                .getEntitiesOfClass(Warden.class, new AABB(x - 20, chest - 8, z - 22, x + 20, chest + 12, z + 18)).size()));
        command("tp @a " + (x + 5) + " " + (chest + 2) + " " + (z + 3) + " facing " + x + " " + (chest + 1) + " " + (z - 2));
        context.waitTicks(80);
        context.takeScreenshot(TestScreenshotOptions.of("warden").withSize(1280, 720));
        command("effect clear @a");
        command("difficulty peaceful");
    }

    /** Merkt sich die Blöcke vor dem Bauen und zählt danach verdächtige Stellen. */
    private final class Snapshot {
        private final Map<BlockPos, BlockState> old = new HashMap<>();

        Snapshot(int cx, int cz, int half) {
            world.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                for (int x = cx - half; x <= cx + half; x++) {
                    for (int z = cz - half; z <= cz + half; z++) {
                        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                        for (int y = top - 8; y <= top + 10; y++) {
                            BlockPos p = new BlockPos(x, y, z);
                            old.put(p, level.getBlockState(p));
                        }
                    }
                }
            });
        }

        int changed() {
            return world.getServer().computeOnServer(server -> (int) old.entrySet().stream()
                    .filter(e -> server.overworld().getBlockState(e.getKey()).getBlock() != e.getValue().getBlock())
                    .count());
        }

        void report(String what) {
            world.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                int changed = 0;
                int logs = 0;
                int doors = 0;
                int blocked = 0;
                StringBuilder examples = new StringBuilder();
                for (Map.Entry<BlockPos, BlockState> e : old.entrySet()) {
                    BlockPos p = e.getKey();
                    BlockState now = level.getBlockState(p);
                    if (now.getBlock() != e.getValue().getBlock()) {
                        changed++;
                    }
                    BlockState wasBelow = old.get(p.below());
                    if (now.is(BlockTags.LOGS) && level.getBlockState(p.below()).isAir()
                            && wasBelow != null && !wasBelow.isAir()) {
                        logs++;
                        if (logs <= 3) {
                            examples.append(" Stamm bei ").append(p.toShortString()).append(';');
                        }
                    }
                    if (now.getBlock() != e.getValue().getBlock() && now.getBlock() instanceof DoorBlock
                            && now.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                        doors++;
                        Direction f = now.getValue(DoorBlock.FACING);
                        if (!level.getBlockState(p.relative(f)).getCollisionShape(level, p.relative(f)).isEmpty()
                                || !level.getBlockState(p.relative(f.getOpposite()))
                                .getCollisionShape(level, p.relative(f.getOpposite())).isEmpty()) {
                            blocked++;
                            examples.append(" Tür bei ").append(p.toShortString()).append(';');
                        }
                    }
                }
                LOG.info("PRUEFUNG {}: {} Blöcke geändert, {} abgeschnittene Stämme, {} neue Türen, davon {} versperrt.{}",
                        what, changed, logs, doors, blocked, examples);
            });
        }
    }
}
