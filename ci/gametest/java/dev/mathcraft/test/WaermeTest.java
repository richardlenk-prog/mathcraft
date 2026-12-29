package dev.mathcraft.test;

import dev.mathcraft.Mathcraft;
import dev.mathcraft.world.TemperatureService;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Kälte im Schneeland, Aufwärmen am Lagerfeuer, Hitze in der Wüste, Abkühlen im Wasser. */
@SuppressWarnings("UnstableApiUsage")
public class WaermeTest implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("MATHCRAFT-TEST");

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        Mathcraft.config.hamletsEnabled = false;
        Mathcraft.config.ruinsEnabled = false;
        Mathcraft.config.disastersEnabled = false;
        Mathcraft.config.dunesEnabled = false;
        Mathcraft.config.seasonsEnabled = false;
        Mathcraft.config.climateEnabled = false;
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            this.world = singleplayer;
            context.runOnClient(mc -> mc.options.renderDistance().set(8));
            context.waitTicks(100);
            int y = singleplayer.getServer().computeOnServer(
                    s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 8, 8));
            command("difficulty peaceful");
            command("weather clear");

            // Winternacht im Schneeland
            command("fillbiome -24 " + (y - 4) + " -24 24 " + (y + 8) + " 24 minecraft:snowy_plains");
            command("time set 18000");
            command("tp @a 0.5 " + y + " 0.5 0 15");
            command("gamemode survival @a");
            context.waitTicks(1100);
            report("Schneeland bei Nacht");
            shot("kalt");

            command("setblock 0 " + y + " 2 minecraft:campfire");
            context.waitTicks(400);
            report("Am Lagerfeuer");
            shot("lagerfeuer");

            // Mittag in der Wüste, mit Eisenrüstung
            command("setblock 0 " + y + " 2 minecraft:air");
            command("fillbiome -24 " + (y - 4) + " -24 24 " + (y + 8) + " 24 minecraft:desert");
            command("fill -8 " + (y - 1) + " -8 8 " + (y - 1) + " 8 minecraft:sand");
            command("item replace entity @a armor.chest with minecraft:iron_chestplate");
            command("item replace entity @a armor.legs with minecraft:iron_leggings");
            command("time set 6000");
            context.waitTicks(700);
            report("Wüste mittags in Rüstung");
            shot("heiss");

            command("fill -2 " + (y - 1) + " -2 2 " + (y - 1) + " 2 minecraft:water");
            context.waitTicks(400);
            report("Im Wasser");
        }
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private void shot(String name) {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }

    private void report(String where) {
        world.getServer().runOnServer(s -> {
            var player = s.getPlayerList().getPlayers().get(0);
            LOG.info("PRUEFUNG Wärme, {}: gefühlt {} Grad, Körper {}, Leben {}, Frost {}", where,
                    Math.round(TemperatureService.felt(s.overworld(), player, null)),
                    TemperatureService.body(player), player.getHealth(), player.getTicksFrozen());
        });
    }
}
