package dev.mathcraft;

import dev.mathcraft.command.MathcraftCommand;
import dev.mathcraft.config.MathcraftConfig;
import dev.mathcraft.disaster.Disasters;
import dev.mathcraft.entity.ModEntities;
import dev.mathcraft.model.DuneModel;
import dev.mathcraft.model.Season;
import dev.mathcraft.model.Wind;
import dev.mathcraft.physics.TreeFelling;
import dev.mathcraft.world.TemperatureService;
import dev.mathcraft.physics.WaterEffects;
import dev.mathcraft.village.HamletService;
import dev.mathcraft.village.RuinService;
import dev.mathcraft.village.WarService;
import dev.mathcraft.village.TraderBoost;
import dev.mathcraft.village.VillageService;
import dev.mathcraft.world.ClimateService;
import dev.mathcraft.world.DuneWalker;
import dev.mathcraft.world.SeasonEffects;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

public class Mathcraft implements ModInitializer {
    public static final String MOD_ID = "mathcraft";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static MathcraftConfig config = new MathcraftConfig();
    public static Wind wind = new Wind(config.windSeed);

    private static DuneModel duneModel = DuneModel.defaults();
    private static final RandomGenerator RNG = new SplittableRandom();
    private static Season lastSeason;

    @Override
    public void onInitialize() {
        config = MathcraftConfig.load(FabricLoader.getInstance().getConfigDir().resolve("mathcraft.properties"));
        wind = new Wind(config.windSeed);
        ModEntities.initialize();
        duneModel = new DuneModel(config.duneHop, 8, 0.6, 0.4, config.duneRepose);

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> MathcraftCommand.register(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(Mathcraft::onServerTick);
        ServerLifecycleEvents.SERVER_STARTED.register(VillageService::load);
        ServerLifecycleEvents.SERVER_STARTED.register(HamletService::load);
        ServerLifecycleEvents.SERVER_STARTED.register(RuinService::load);
        TreeFelling.register();
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            VillageService.save();
            HamletService.save();
            RuinService.save();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            lastSeason = null;
            Disasters.reset();
            ClimateService.reset();
            VillageService.reset();
            HamletService.reset();
            RuinService.reset();
            TreeFelling.reset();
            WaterEffects.reset();
            WarService.reset();
            TemperatureService.reset();
        });
        TraderBoost.register();

        LOGGER.info("Mathcraft geladen: Jahreszeiten={}, Dünen={}, Katastrophen={}, Klima={}, Dörfer={}, Händler={}",
                config.seasonsEnabled, config.dunesEnabled, config.disastersEnabled, config.climateEnabled,
                config.villagesEnabled, config.traderBetterOffers);
    }

    private static void onServerTick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level == null) {
            return;
        }
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            return;
        }
        long time = level.getGameTime();
        Season.Position pos = Season.at(time, config.seasonDays);
        Wind.State w = wind.at(time);

        // Zuerst das Klima, denn Schneefall und Schneedecke richten sich danach, wo es regnet und schneit.
        ClimateService.tick(level, players, time, wind.climate(time), pos.season(), config, RNG);

        if (config.seasonsEnabled) {
            if (lastSeason != null && lastSeason != pos.season()) {
                server.getPlayerList().broadcastSystemMessage(
                        Component.literal("Neue Jahreszeit: " + pos.season().germanName() + " (Jahr " + pos.year() + ")"),
                        false);
            }
            lastSeason = pos.season();
            for (ServerPlayer player : players) {
                SeasonEffects.apply(level, pos.season(), player.getBlockX(), player.getBlockZ(),
                        config.seasonRadius, config.seasonAttempts, config.snowMaxLayers,
                        ClimateService.regionOf(player), RNG);
            }
        }

        if (config.dunesEnabled) {
            for (ServerPlayer player : players) {
                DuneWalker.apply(level, duneModel, w, player.getBlockX(), player.getBlockZ(),
                        config.duneRadius, config.duneAttempts, RNG);
            }
        }

        if (config.villagesEnabled) {
            VillageService.tick(level, players, time, pos.season(), config, RNG);
        }

        // Immer aufrufen: Ein per Befehl gestarteter Weiler wird auch gebaut, wenn keine von selbst entstehen sollen.
        HamletService.tick(level, players, time, config);
        RuinService.tick(level, players, time, config);
        TreeFelling.tick(level);
        WaterEffects.tick(level, players, time, config);
        TemperatureService.tick(level, players, time, pos.season(), config);

        Disasters.tick(level, players, time, config, pos, w, RNG);
    }
}
