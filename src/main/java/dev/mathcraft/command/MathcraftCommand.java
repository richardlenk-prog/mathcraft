package dev.mathcraft.command;

import com.mojang.brigadier.CommandDispatcher;
import dev.mathcraft.Mathcraft;
import dev.mathcraft.disaster.Avalanche;
import dev.mathcraft.disaster.Disasters;
import dev.mathcraft.disaster.Meteors;
import dev.mathcraft.disaster.Tsunami;
import dev.mathcraft.disaster.Wildfire;
import dev.mathcraft.model.Climate;
import dev.mathcraft.model.Precipitation;
import dev.mathcraft.model.Season;
import dev.mathcraft.model.VillageRegistry;
import dev.mathcraft.model.Wind;
import dev.mathcraft.model.RuinPlan;
import dev.mathcraft.village.HamletService;
import dev.mathcraft.world.TemperatureService;
import dev.mathcraft.village.RuinService;
import dev.mathcraft.village.WarService;
import dev.mathcraft.village.VillageService;
import dev.mathcraft.world.ClimateBlocks;
import dev.mathcraft.world.ClimateService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/**
 * /mathcraft                 Hilfe
 * /mathcraft season          aktuelle Jahreszeit
 * /mathcraft wind            aktueller Wind
 * /mathcraft quake light|strong|huge   Erdbeben (Stärke 4,5 / 6,0 / 7,5) mit Nachbeben
 * /mathcraft avalanche       Lawine am nächsten verschneiten Hang
 * /mathcraft wave            Flutwelle von der nächsten Küste
 * /mathcraft fire            Waldbrand in der Nähe
 * /mathcraft climate         Hauptwind, Luftfeuchte, Niederschlag (Schnee oder Regen) und Klimazone an deiner Stelle
 * /mathcraft climate fast    Zeitraffer: Landschaftswandel in 48 Blöcken Umkreis sofort sichtbar machen
 * /mathcraft village         Zustand des nächsten Dorfes: Größe, Häuser, Stadtmauer, Wächter
 * /mathcraft village grow    sofort ein neues Haus bauen
 * /mathcraft village day     einen Tag Wachstum sofort rechnen (Zuzug, Hausbau)
 * /mathcraft village wall    sofort die Stadtmauer bauen
 * /mathcraft hamlet          nächster bekannter Weiler
 * /mathcraft hamlet build    einen Weiler 40 Blöcke nördlich bauen
 *
 * Bewusst ohne Zahlenargumente und ohne Rechtebeschränkung, damit es mit den Befehlsänderungen
 * neuer Minecraft-Versionen möglichst wenig Berührungspunkte gibt. Die Katastrophen-Befehle,
 * "climate fast" und "village grow|day|wall" lassen sich in der Konfiguration abschalten (allow_disaster_commands).
 */
public final class MathcraftCommand {
    private MathcraftCommand() {
    }

    private static final RandomGenerator RNG = new SplittableRandom();

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mathcraft")
                .executes(ctx -> help(ctx.getSource()))
                .then(Commands.literal("season").executes(ctx -> season(ctx.getSource())))
                .then(Commands.literal("temp").executes(ctx -> temperature(ctx.getSource())))
                .then(Commands.literal("wind").executes(ctx -> wind(ctx.getSource())))
                .then(Commands.literal("quake")
                        .then(Commands.literal("light").executes(ctx -> quake(ctx.getSource(), 4.5)))
                        .then(Commands.literal("strong").executes(ctx -> quake(ctx.getSource(), 6.0)))
                        .then(Commands.literal("huge").executes(ctx -> quake(ctx.getSource(), 7.5))))
                .then(Commands.literal("avalanche").executes(ctx -> avalanche(ctx.getSource())))
                .then(Commands.literal("wave").executes(ctx -> wave(ctx.getSource())))
                .then(Commands.literal("fire").executes(ctx -> fire(ctx.getSource())))
                .then(Commands.literal("meteor").executes(ctx -> meteor(ctx.getSource())))
                .then(Commands.literal("climate").executes(ctx -> climate(ctx.getSource()))
                        .then(Commands.literal("fast").executes(ctx -> climateFast(ctx.getSource()))))
                .then(Commands.literal("hamlet").executes(ctx -> hamlet(ctx.getSource()))
                        .then(Commands.literal("build").executes(ctx -> hamletBuild(ctx.getSource()))))
                .then(Commands.literal("ruin").executes(ctx -> ruin(ctx.getSource()))
                        .then(Commands.literal("tower").executes(ctx -> ruinBuild(ctx.getSource(), RuinPlan.Kind.TOWER)))
                        .then(Commands.literal("fort").executes(ctx -> ruinBuild(ctx.getSource(), RuinPlan.Kind.FORT)))
                        .then(Commands.literal("castle").executes(ctx -> ruinBuild(ctx.getSource(), RuinPlan.Kind.CASTLE))))
                .then(Commands.literal("war").executes(ctx -> village(ctx.getSource(), Action.WAR))
                        .then(Commands.literal("start").executes(ctx -> village(ctx.getSource(), Action.WAR)))
                        .then(Commands.literal("stop").executes(ctx -> {
                            say(ctx.getSource(), WarService.stop());
                            return 1;
                        })))
                .then(Commands.literal("village").executes(ctx -> village(ctx.getSource(), Action.INFO))
                        .then(Commands.literal("grow").executes(ctx -> village(ctx.getSource(), Action.GROW)))
                        .then(Commands.literal("day").executes(ctx -> village(ctx.getSource(), Action.DAY)))
                        .then(Commands.literal("wall").executes(ctx -> village(ctx.getSource(), Action.WALL)))));
    }

    private static void say(CommandSourceStack src, String text) {
        src.sendSuccess(() -> Component.literal(text), false);
    }

    private static int help(CommandSourceStack src) {
        say(src, "Mathcraft: /mathcraft season | wind | climate | climate fast | village | temp");
        say(src, "Dörfer: /mathcraft village grow | day | wall, Weiler: /mathcraft hamlet | hamlet build");
        say(src, "Ruinen: /mathcraft ruin | ruin tower|fort|castle, Krieg: /mathcraft war start|stop");
        say(src, "Katastrophen: /mathcraft quake light|strong|huge | avalanche | wave | fire | meteor");
        return 1;
    }

    private static int season(CommandSourceStack src) {
        if (!Mathcraft.config.seasonsEnabled) {
            say(src, "Jahreszeiten sind in der Konfiguration ausgeschaltet.");
            return 1;
        }
        long time = src.getServer().overworld().getGameTime();
        Season.Position p = Season.at(time, Mathcraft.config.seasonDays);
        say(src, p.season().germanName() + ", Tag " + p.dayInSeason() + " von " + p.daysPerSeason()
                + " (Jahr " + p.year() + ")");
        return 1;
    }

    private static int temperature(CommandSourceStack src) {
        ServerPlayer player = src.getPlayer();
        if (player == null) {
            say(src, "Diesen Befehl muss ein Spieler eingeben.");
            return 0;
        }
        ServerLevel level = src.getServer().overworld();
        Season.Position p = Season.at(level.getGameTime(), Mathcraft.config.seasonDays);
        double felt = TemperatureService.felt(level, player,
                Mathcraft.config.seasonsEnabled ? p.season() : null);
        say(src, "Gefühlte Temperatur: " + Math.round(felt) + " °C. Körper: " + TemperatureService.body(player)
                + " (unter -40 frierst du, über 40 schwitzt du).");
        return 1;
    }

    private static int wind(CommandSourceStack src) {
        long time = src.getServer().overworld().getGameTime();
        Wind.State w = Mathcraft.wind.at(time);
        say(src, "Der Wind weht nach " + w.compass() + ", Stärke " + Math.round(w.strength() * 100) + " %");
        return 1;
    }

    /** Prüft Konfiguration und Dimension. Gibt die Oberwelt zurück oder null (mit Erklärung an den Spieler). */
    private static ServerLevel disasterLevel(CommandSourceStack src) {
        if (!Mathcraft.config.allowDisasterCommands) {
            say(src, "Dieser Befehl ist in der Konfiguration ausgeschaltet (allow_disaster_commands).");
            return null;
        }
        ServerLevel overworld = src.getServer().overworld();
        if (src.getLevel() != overworld) {
            say(src, "Das gibt es nur in der Oberwelt.");
            return null;
        }
        return overworld;
    }

    private static int quake(CommandSourceStack src, double magnitude) {
        ServerLevel level = disasterLevel(src);
        if (level == null) {
            return 0;
        }
        BlockPos here = BlockPos.containing(src.getPosition());
        int x = here.getX() + RNG.nextInt(41) - 20;
        int z = here.getZ() + RNG.nextInt(41) - 20;
        Disasters.quake(level, x, z, magnitude, level.getGameTime(), RNG);
        return 1;
    }

    private static int meteor(CommandSourceStack src) {
        ServerLevel level = disasterLevel(src);
        if (level == null) {
            return 0;
        }
        Meteors.shower(level, BlockPos.containing(src.getPosition()), RNG);
        return 1;
    }

    private static int avalanche(CommandSourceStack src) {
        ServerLevel level = disasterLevel(src);
        if (level == null) {
            return 0;
        }
        boolean ok = Avalanche.releaseNear(level, BlockPos.containing(src.getPosition()), 48, 150, RNG);
        if (!ok) {
            say(src, "Kein lawinenreifer Hang in der Nähe: gebraucht werden mindestens 3 Schichten Schnee und Gefälle.");
        }
        return ok ? 1 : 0;
    }

    private static int wave(CommandSourceStack src) {
        ServerLevel level = disasterLevel(src);
        if (level == null) {
            return 0;
        }
        boolean ok = Tsunami.start(level, BlockPos.containing(src.getPosition()), 7.0);
        if (!ok) {
            say(src, "Keine passende Küste in der Nähe (Meer und flaches Land innerhalb von 64 Blöcken nötig).");
        }
        return ok ? 1 : 0;
    }

    private static int climate(CommandSourceStack src) {
        if (!Mathcraft.config.climateEnabled) {
            say(src, "Das Klima ist in der Konfiguration ausgeschaltet.");
            return 1;
        }
        ServerLevel level = src.getServer().overworld();
        if (src.getLevel() != level) {
            say(src, "Klima gibt es nur in der Oberwelt.");
            return 0;
        }
        BlockPos here = BlockPos.containing(src.getPosition());
        long time = level.getGameTime();
        Wind.State w = Mathcraft.wind.climate(time);
        ClimateService.Region r = ClimateService.compute(level, here.getX(), here.getZ(),
                ClimateService.radiusCells(Mathcraft.config), w, time);
        double humidity = r.humidityAt(here.getX(), here.getZ());
        double rain = r.rainAt(here.getX(), here.getZ());

        say(src, "Hauptwind: nach " + w.compass() + ", Stärke " + Math.round(w.strength() * 100) + " %");
        say(src, String.format(Locale.GERMANY, "Luftfeuchte hier: %.0f %%, Regenmenge: %.2f, Wolken: %.0f %%",
                humidity * 100.0, rain, r.cloudAt(here.getX(), here.getZ()) * 100.0));

        Season season = Season.at(time, Mathcraft.config.seasonDays).season();
        Precipitation.Result fall = Precipitation.at(season, here.getY(), humidity, rain);
        String line;
        if (fall.kind() == Precipitation.Kind.NONE) {
            line = "Niederschlag hier: keiner";
        } else {
            line = String.format(Locale.GERMANY, "Niederschlag hier: %s, Stärke %.0f %%",
                    fall.kind() == Precipitation.Kind.SNOW ? "Schnee" : "Regen", fall.intensity() * 100.0);
        }
        int snowline = Precipitation.snowline(season);
        line += snowline <= 0 ? ". Schneegrenze: überall (Winter)" : ". Schneegrenze: ab Höhe " + snowline;
        say(src, line);

        Climate.Zone zone = r.zoneAt(here.getX(), here.getZ());
        if (zone == Climate.Zone.DRY) {
            say(src, "Regenschatten: Berge in Windrichtung halten den Regen ab. Das Land trocknet mit der Zeit aus.");
        } else if (zone == Climate.Zone.WET) {
            say(src, "Regenseite: Die Luft staut sich am Hang und regnet ab. Das Land wird mit der Zeit grüner.");
        } else {
            say(src, "Normales Klima: weder deutlich trocken noch besonders feucht.");
        }
        return 1;
    }

    private static int climateFast(CommandSourceStack src) {
        ServerLevel level = disasterLevel(src);
        if (level == null) {
            return 0;
        }
        if (!Mathcraft.config.climateEnabled) {
            say(src, "Das Klima ist in der Konfiguration ausgeschaltet.");
            return 1;
        }
        BlockPos here = BlockPos.containing(src.getPosition());
        long time = level.getGameTime();
        Wind.State w = Mathcraft.wind.climate(time);
        ClimateService.Region r = ClimateService.compute(level, here.getX(), here.getZ(),
                ClimateService.radiusCells(Mathcraft.config), w, time);
        int changed = 0;
        for (int round = 0; round < 20; round++) {
            changed += ClimateBlocks.applyNear(level, r, here.getX(), here.getZ(), 48, 2500, 5.0,
                    Mathcraft.config.climateTrees, RNG);
        }
        if (changed == 0) {
            say(src, "Hier ist weder Regenseite noch Regenschatten. Geh zu einem hohen Berg und probiere es dort.");
        } else {
            say(src, "Zeitraffer: " + changed + " Blöcke im Umkreis von 48 Blöcken verändert. "
                    + "Nochmal ausführen, um weiterzukommen.");
        }
        return 1;
    }

    private enum Action { INFO, GROW, DAY, WALL, WAR }

    private static int village(CommandSourceStack src, Action action) {
        if (!Mathcraft.config.villagesEnabled) {
            say(src, "Wachsende Dörfer sind in der Konfiguration ausgeschaltet.");
            return 1;
        }
        ServerLevel level = action == Action.INFO ? src.getServer().overworld() : disasterLevel(src);
        if (level == null) {
            return 0;
        }
        if (src.getLevel() != src.getServer().overworld()) {
            say(src, "Das gibt es nur in der Oberwelt.");
            return 0;
        }
        VillageRegistry.Village v = VillageService.nearest(BlockPos.containing(src.getPosition()));
        if (v == null) {
            say(src, "Kein Dorf im Umkreis von 160 Blöcken bekannt. Dörfer werden an ihrer Glocke erkannt, sobald sie geladen sind.");
            return 0;
        }
        switch (action) {
            case INFO -> {
                for (String line : VillageService.describe(level, v, Mathcraft.config)) {
                    say(src, line);
                }
            }
            case GROW -> say(src, VillageService.growNow(level, v));
            case WALL -> say(src, VillageService.wallNow(level, v));
            case WAR -> say(src, VillageService.warNow(level, v, Mathcraft.config));
            case DAY -> say(src, VillageService.dayNow(level, v,
                    Season.at(level.getGameTime(), Mathcraft.config.seasonDays).season(), Mathcraft.config, RNG));
        }
        return 1;
    }

    private static int hamlet(CommandSourceStack src) {
        say(src, HamletService.describe(BlockPos.containing(src.getPosition())));
        return 1;
    }

    private static int hamletBuild(CommandSourceStack src) {
        ServerLevel level = disasterLevel(src);
        if (level == null) {
            return 0;
        }
        say(src, HamletService.buildHere(level, BlockPos.containing(src.getPosition())));
        return 1;
    }

    private static int ruin(CommandSourceStack src) {
        say(src, RuinService.describe(BlockPos.containing(src.getPosition())));
        return 1;
    }

    private static int ruinBuild(CommandSourceStack src, RuinPlan.Kind kind) {
        ServerLevel level = disasterLevel(src);
        if (level == null) {
            return 0;
        }
        say(src, RuinService.buildHere(level, BlockPos.containing(src.getPosition()), kind));
        return 1;
    }

    private static int fire(CommandSourceStack src) {
        ServerLevel level = disasterLevel(src);
        if (level == null) {
            return 0;
        }
        boolean ok = Wildfire.start(level, BlockPos.containing(src.getPosition()), 8, 24, true, RNG);
        if (!ok) {
            say(src, "Kein brennbarer Wald oder Graswuchs in der Nähe.");
        }
        return ok ? 1 : 0;
    }
}
