package dev.mathcraft.test;

import dev.mathcraft.Mathcraft;
import dev.mathcraft.entity.GuardEntity;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Baut im echten Spiel alles auf, was man sehen kann, und fotografiert es. */
@SuppressWarnings("UnstableApiUsage")
public class BilderTest implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("MATHCRAFT-TEST");

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private int ground;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        // Für ruhige Bilder: keine Zufallsereignisse, keine Weiler von selbst.
        Mathcraft.config.hamletsEnabled = false;
        Mathcraft.config.disastersEnabled = false;
        Mathcraft.config.dunesEnabled = false;
        Mathcraft.config.seasonsEnabled = false;
        Mathcraft.config.climateEnabled = false;
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            this.world = singleplayer;
            context.runOnClient(mc -> mc.options.renderDistance().set(8));
            context.waitTicks(100);
            ground = singleplayer.getServer().computeOnServer(
                    server -> server.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 8, 8));
            command("gamemode spectator @a");
            command("time set 6000");
            command("weather clear");
            guards();
            village();
            hamlet();
        }
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private void shot(String name, double x, double y, double z, double lx, double ly, double lz) {
        command("tp @a " + x + " " + y + " " + z + " facing " + lx + " " + ly + " " + lz);
        context.waitTicks(20);
        context.waitTicks(100);
        context.waitTicks(40);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
        LOG.info("Bild {} gemacht", name);
    }

    /** Alle Wächter in allen fünf Dorfarten: je Reihe eine Art (Ritter, Schütze, Hauptmann). */
    private void guards() {
        int y = ground;
        String[] types = {"guard_knight", "guard_archer", "guard_captain"};
        String[] styles = {"ebene", "taiga", "wueste", "savanne", "schnee"};
        command("tp @a 200 " + (y + 4) + " 190");
        context.waitTicks(100);
        for (int style = 0; style < 5; style++) {
            for (int t = 0; t < 3; t++) {
                command("summon mathcraft:" + types[t] + " " + (196 + 2 * t + 30 * style) + ".5 " + y + " 200.5 {NoAI:1b,Rotation:[180f,0f]}");
            }
        }
        context.waitTicks(40);
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            for (GuardEntity guard : level.getEntitiesOfClass(GuardEntity.class, new AABB(180, y - 5, 190, 360, y + 8, 210))) {
                guard.setStyle((guard.blockPosition().getX() - 195) / 30);
                guard.equip();
            }
        });
        for (int style = 0; style < 5; style++) {
            double x = 198.5 + 30 * style;
            shot("waechter-" + styles[style], x, y + 0.4, 197.0, x, y + 1.0, 200.5);
        }
    }

    private void village() {
        int y = ground;
        command("tp @a 0.5 " + (y + 30) + " 0.5");
        context.waitTicks(100);
        command("setblock 0 " + y + " 0 minecraft:bell");
        context.waitTicks(220);
        for (int i = 0; i < 16; i++) {
            command("summon minecraft:villager " + (i % 4 * 2 - 3) + " " + y + " " + (i / 4 * 2 + 2));
        }
        for (int i = 0; i < 10; i++) {
            command("execute positioned 0 " + y + " 0 run mathcraft village grow");
            context.waitTicks(40);
        }
        shot("dorf-haeuser", 30, y + 25, 30, 0, y, 0);
        shot("dorf-strasse", 4.5, y + 6, -4.5, -10, y + 1, 8);
        command("tp @a 0.5 " + (y + 30) + " 0.5");
        context.waitTicks(40);
        command("execute positioned 0 " + y + " 0 run mathcraft village wall");
        context.waitTicks(600);
        int radius = world.getServer().computeOnServer(server -> wallRadius(server.overworld(), y));
        LOG.info("Mauerradius: {}", radius);
        shot("stadt-von-oben", radius + 18, y + 45, radius + 18, 0, y, 0);
        shot("stadttor", 4, y + 5, -radius - 16, 0, y + 4, -radius);
        shot("mauer-und-turm", radius + 16, y + 9, -radius - 14, radius - 6, y + 5, -radius);
        int c = radius - 3;
        shot("turmzimmer", -c + 1.8, y + 0.8, -c + 1.8, -c - 2, y, -c - 2);

        command("tp @a 0.5 " + (y + 30) + " 0.5");
        context.waitTicks(2600);
        logGuards(y);
        command("time set 13500");
        context.waitTicks(500);
        shot("waechter-am-tor-abends", 3, y + 3, -radius + 9, 0, y + 2, -radius);
        shot("schuetze-auf-dem-turm", c - 6, y + 14, -c + 6, c, y + 11, -c);
        command("time set 6000");
    }

    /** Sucht die Westmauer vom Dorfplatz aus, um den Radius zu kennen. */
    private static int wallRadius(ServerLevel level, int y) {
        for (int x = 60; x > 10; x--) {
            if (!level.getBlockState(new BlockPos(-x, y + 1, 12)).isAir()
                    && !level.getBlockState(new BlockPos(-x, y + 4, 12)).isAir()) {
                return x;
            }
        }
        LOG.error("Keine Mauer gefunden");
        return 30;
    }

    private void logGuards(int y) {
        world.getServer().runOnServer(server -> {
            var guards = server.overworld().getEntitiesOfClass(GuardEntity.class, new AABB(-70, y - 5, -70, 70, y + 20, 70));
            LOG.info("Wächter im Dorf: {}", guards.size());
            for (GuardEntity g : guards) {
                LOG.info("  {} bei {}", g.getType(), g.blockPosition());
            }
        });
    }

    private void hamlet() {
        int y = ground;
        command("tp @a 600.5 " + (y + 30) + " 600.5");
        context.waitTicks(100);
        context.waitTicks(100);
        command("execute positioned 600 " + y + " 600 run mathcraft hamlet build");
        context.waitTicks(400);
        shot("weiler-von-oben", 618, y + 30, 590, 600, y, 560);
        shot("weiler-aus-der-naehe", 606, y + 7, 581, 594, y + 1, 553);
        shot("weiler-felder", 585, y + 9, 592, 600, y, 575);
    }
}
