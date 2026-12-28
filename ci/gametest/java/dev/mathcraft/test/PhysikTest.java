package dev.mathcraft.test;

import dev.mathcraft.Mathcraft;
import dev.mathcraft.physics.WaterEffects;
import dev.mathcraft.world.GameTags;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Baum fällen, Wasserfall und Flussströmung. */
@SuppressWarnings("UnstableApiUsage")
public class PhysikTest implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("MATHCRAFT-TEST");

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private int y;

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
            y = singleplayer.getServer().computeOnServer(
                    s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 8, 8));
            command("time set 6000");
            command("weather clear");
            command("gamemode spectator @a");
            tree();
            waterfall();
            river();
        }
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private void shot(String name, double px, double py, double pz, double lx, double ly, double lz) {
        command("tp @a " + px + " " + py + " " + pz + " facing " + lx + " " + ly + " " + lz);
        context.waitTicks(100);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }

    private void tree() {
        command("tp @a 0 " + (y + 8) + " 12");
        context.waitTicks(100);
        command("place feature minecraft:fancy_oak 0 " + y + " 0");
        context.waitTicks(40);
        shot("baum-vorher", 14, y + 7, 12, 0, y + 3, -3);
        command("gamemode survival @a");
        // Blick nach Norden: Der Baum soll dorthin fallen.
        command("tp @a 0.5 " + y + " 2.5 180 0");
        context.waitTicks(20);
        world.getServer().runOnServer(s -> s.getPlayerList().getPlayers().get(0).gameMode
                .destroyBlock(new BlockPos(0, y, 0)));
        context.waitTicks(3);
        command("gamemode spectator @a");
        context.waitTicks(3);
        context.takeScreenshot(TestScreenshotOptions.of("baum-faellt").withSize(1280, 720));
        context.waitTicks(260);
        shot("baum-gefallen", 14, y + 7, 12, 0, y + 1, -5);
        world.getServer().runOnServer(s -> {
            int standing = 0;
            int lying = 0;
            int leaves = 0;
            for (BlockPos p : BlockPos.betweenClosed(-12, y, -24, 12, y + 24, 8)) {
                var state = s.overworld().getBlockState(p);
                if (state.is(GameTags.LOGS)) {
                    if (p.getY() > y + 1) {
                        standing++;
                    } else {
                        lying++;
                    }
                }
                if (state.is(GameTags.LEAVES)) {
                    leaves++;
                }
            }
            LOG.info("PRUEFUNG Baum: {} Stämme oben, {} am Boden, {} Blätter übrig", standing, lying, leaves);
        });
    }

    private void waterfall() {
        int x = 60;
        command("tp @a " + x + " " + (y + 20) + " 20");
        context.waitTicks(100);
        command("fill " + (x - 3) + " " + y + " -4 " + (x + 3) + " " + (y + 11) + " -1 minecraft:stone");
        command("fill " + (x - 1) + " " + (y + 11) + " -3 " + (x + 1) + " " + (y + 11) + " -1 minecraft:water");
        context.waitTicks(200);
        shot("wasserfall", x + 7, y + 5, 11, x, y + 4, 0);
        world.getServer().runOnServer(s -> LOG.info("PRUEFUNG Wasserfälle erkannt: {}", WaterEffects.knownFalls()));
    }

    private void river() {
        int x = 140;
        command("tp @a " + x + " " + (y + 14) + " 20");
        context.waitTicks(100);
        command("fillbiome " + (x - 32) + " " + (y - 8) + " -16 " + (x + 32) + " " + (y + 8) + " 16 minecraft:river");
        command("fill " + (x - 28) + " " + (y - 2) + " -3 " + (x + 28) + " " + (y - 1) + " 3 minecraft:water");
        context.waitTicks(100);
        command("summon minecraft:item " + x + " " + (y - 0.5) + " 0 {Item:{id:\"minecraft:oak_planks\",count:1}}");
        command("summon minecraft:oak_boat " + x + " " + y + " 1.5");
        context.waitTicks(20);
        double before = itemX(x);
        context.waitTicks(100);
        LOG.info("PRUEFUNG Fluss: Gegenstand in 5 Sekunden von {} nach {} getrieben", before, itemX(x));
        shot("fluss", x - 8, y + 6, 10, x + 6, y - 1, 0);
    }

    private double itemX(int x) {
        return world.getServer().computeOnServer(s -> s.overworld()
                .getEntitiesOfClass(ItemEntity.class, new AABB(x - 40, y - 8, -8, x + 40, y + 8, 8))
                .stream().mapToDouble(ItemEntity::getX).findFirst().orElse(Double.NaN));
    }
}
