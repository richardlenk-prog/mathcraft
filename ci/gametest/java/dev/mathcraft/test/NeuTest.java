package dev.mathcraft.test;

import dev.mathcraft.Mathcraft;
import dev.mathcraft.entity.GuardEntity;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Ruinen, Verlies, Schätze und der Städtekrieg auf flachem Land. */
@SuppressWarnings("UnstableApiUsage")
public class NeuTest implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("MATHCRAFT-TEST");

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private int y;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        Mathcraft.config.hamletsEnabled = false;
        Mathcraft.config.ruinsEnabled = false;
        Mathcraft.config.warsEnabled = false;
        Mathcraft.config.disastersEnabled = false;
        Mathcraft.config.dunesEnabled = false;
        Mathcraft.config.seasonsEnabled = false;
        Mathcraft.config.climateEnabled = false;
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            this.world = singleplayer;
            context.runOnClient(mc -> mc.options.renderDistance().set(8));
            context.waitTicks(100);
            y = singleplayer.getServer().computeOnServer(
                    s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 8, 8));
            command("gamemode spectator @a");
            command("time set 6000");
            command("weather clear");
            ruins();
            war();
        }
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private void shot(String name, double px, double py, double pz, double lx, double ly, double lz) {
        command("tp @a " + px + " " + py + " " + pz + " facing " + lx + " " + ly + " " + lz);
        context.waitTicks(160);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
        LOG.info("Bild {} gemacht", name);
    }

    private void build(String kind, int x, int z, int half) {
        int from = z + half + 20;
        command("tp @a " + x + " " + (y + 30) + " " + from);
        context.waitTicks(200);
        command("execute positioned " + x + " " + y + " " + from + " run mathcraft ruin " + kind);
        context.waitTicks(300);
    }

    private void ruins() {
        build("tower", 300, 0, 6);
        shot("turmruine", 313, y + 10, 15, 300, y + 3, 0);
        build("fort", 420, 0, 11);
        shot("festung", 440, y + 20, 22, 420, y, 0);
        build("castle", 600, 0, 21);
        shot("burg-von-oben", 634, y + 38, 36, 600, y + 2, -2);
        shot("burg-vom-tor", 605, y + 5, 36, 600, y + 6, 0);
        shot("burg-hof", 608, y + 6, 14, 598, y + 3, -6);
        command("effect give @a minecraft:night_vision 1000 0 true");
        shot("verlies", 605, y - 6, 3, 598, y - 8, -8);
        command("effect clear @a");
        world.getServer().runOnServer(server -> {
            var level = server.overworld();
            int chests = 0;
            int items = 0;
            for (BlockPos p : BlockPos.betweenClosed(580, y - 12, -22, 620, y + 16, 22)) {
                if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity chest) {
                    chests++;
                    chest.unpackLootTable(null);
                    for (int i = 0; i < chest.getContainerSize(); i++) {
                        if (!chest.getItem(i).isEmpty()) {
                            items++;
                        }
                    }
                }
            }
            LOG.info("PRUEFUNG Burg: {} Truhen, {} belegte Fächer", chests, items);
        });
        // Als Spieler ins Verlies: der Warden soll erscheinen.
        command("difficulty normal");
        command("tp @a 600.5 " + (y - 9) + " 2.5");
        command("gamemode survival @a");
        command("effect give @a minecraft:resistance 100 4 true");
        context.waitTicks(100);
        command("gamemode spectator @a");
        world.getServer().runOnServer(server -> LOG.info("PRUEFUNG Warden im Verlies: {}", server.overworld()
                .getEntitiesOfClass(net.minecraft.world.entity.monster.warden.Warden.class,
                        new AABB(580, y - 20, -22, 620, y + 10, 22)).size()));
        command("effect give @a minecraft:night_vision 1000 0 true");
        shot("warden", 606, y - 6, 3, 600, y - 8, -3);
        command("effect clear @a");
        command("difficulty peaceful");
    }

    private void city(int x) {
        command("tp @a " + x + " " + (y + 30) + " 0.5");
        context.waitTicks(100);
        command("setblock " + x + " " + y + " 0 minecraft:bell");
        context.waitTicks(220);
        for (int i = 0; i < 20; i++) {
            command("summon minecraft:villager " + (x + i % 5 * 2 - 4) + " " + y + " " + (i / 5 * 2 + 2));
        }
        command("execute positioned " + x + " " + y + " 0 run mathcraft village wall");
        context.waitTicks(2000);
    }

    private void war() {
        command("difficulty normal");
        command("gamerule spawn_mobs false");
        city(0);
        city(170);
        command("tp @a 0.5 " + (y + 30) + " 0.5");
        context.waitTicks(1400);
        count("vorher");
        command("execute positioned 0 " + y + " 0 run mathcraft war");
        context.waitTicks(260);
        int r = world.getServer().computeOnServer(server -> {
            for (int x = 60; x > 10; x--) {
                if (!server.overworld().getBlockState(new BlockPos(x, y + 4, 12)).isAir()) {
                    return x;
                }
            }
            return 30;
        });
        shot("krieg-angriff", r + 20, y + 14, 16, r, y + 2, 0);
        context.waitTicks(100);
        shot("krieg-am-tor", r - 6, y + 9, 12, r + 4, y + 1, 0);
        count("im Kampf");
        command("tp @a 0.5 " + (y + 30) + " 0.5");
        context.waitTicks(1200);
        count("später");
    }

    private void count(String when) {
        world.getServer().runOnServer(server -> {
            var guards = server.overworld().getEntitiesOfClass(GuardEntity.class, new AABB(-90, y - 5, -90, 90, y + 30, 90));
            LOG.info("PRUEFUNG Krieg {}: {} Verteidiger, {} Angreifer", when,
                    guards.stream().filter(g -> g.raidTarget() == 0).count(),
                    guards.stream().filter(g -> g.raidTarget() != 0).count());
        });
    }
}
