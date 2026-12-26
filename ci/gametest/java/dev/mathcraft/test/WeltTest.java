package dev.mathcraft.test;

import dev.mathcraft.Mathcraft;
import dev.mathcraft.model.VillageRegistry;
import dev.mathcraft.village.VillageService;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.block.DoorBlock;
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
            village();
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

    private void village() {
        BlockPos found = world.getServer().computeOnServer(
                s -> s.overworld().findNearestMapStructure(StructureTags.VILLAGE, new BlockPos(0, 64, 0), 100, false));
        if (found == null) {
            LOG.error("Kein Dorf gefunden");
            return;
        }
        LOG.info("Natürliches Dorf bei {} {}", found.getX(), found.getZ());
        goTo(found.getX(), found.getZ());
        context.waitTicks(300);
        VillageRegistry.Village v = VillageService.nearest(new BlockPos(found.getX(), 80, found.getZ()));
        if (v == null) {
            LOG.error("Die Mod hat im Dorf keine Glocke gefunden");
            aerial("dorf-ohne-glocke", found.getX(), found.getZ(), 35, 35);
            return;
        }
        LOG.info("Dorf der Mod bei {} {} {}, Stil {}", v.x, v.y, v.z, v.style);
        aerial("dorf-vorher", v.x, v.z, 40, 38);
        Snapshot before = new Snapshot(v.x, v.z, 55);
        command("tp @a " + v.x + " " + (v.y + 30) + " " + v.z);
        context.waitTicks(60);
        for (int i = 0; i < 8; i++) {
            command("execute positioned " + v.x + " " + v.y + " " + v.z + " run mathcraft village grow");
            context.waitTicks(60);
        }
        LOG.info("Neue Häuser: {}", v.houses);
        before.report("Häuser");
        aerial("dorf-mit-neuen-haeusern", v.x, v.z, 40, 38);
        command("tp @a " + v.x + " " + (v.y + 30) + " " + v.z);
        context.waitTicks(100);
        command("execute positioned " + v.x + " " + v.y + " " + v.z + " run mathcraft village wall");
        context.waitTicks(900);
        int r = v.wallRadius;
        LOG.info("Mauerradius {}, fertig: {}", r, v.wallDone);
        before.report("Häuser und Mauer");
        aerial("dorf-mit-mauer", v.x, v.z, r + 20, 50);
        int[][] sides = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        String[] names = {"nord", "ost", "sued", "west"};
        for (int i = 0; i < 4; i++) {
            int gx = v.x + sides[i][0] * r;
            int gz = v.z + sides[i][1] * r;
            int y = surface(gx, gz);
            shot("tor-" + names[i], v.x + sides[i][0] * (r + 16) + sides[i][1] * 8, y + 8,
                    v.z + sides[i][1] * (r + 16) - sides[i][0] * 8, gx, y - 1, gz);
        }
    }

    private void hamlets() {
        int built = 0;
        int tried = 0;
        for (int i = 0; i < 24 && built < 4; i++) {
            int x = 700 + (i % 6) * 180;
            int z = 700 + (i / 6) * 220;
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
            aerial("weiler" + built, x, z, 24, 28);
            int y = surface(x, z + 20);
            shot("weiler" + built + "-nah", x + 8, y + 6, z + 24, x - 4, y - 2, z - 4);
        }
        LOG.info("Weiler gebaut: {} von {} Versuchen", built, tried);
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
                        for (int y = top - 8; y <= top + 16; y++) {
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
