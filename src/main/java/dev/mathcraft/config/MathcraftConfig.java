package dev.mathcraft.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Einfache Konfiguration in config/mathcraft.properties. Fehlende oder kaputte Werte fallen auf Standardwerte zurück. */
public final class MathcraftConfig {
    public boolean seasonsEnabled = true;
    public int seasonDays = 8;
    public int seasonRadius = 48;
    public int seasonAttempts = 8;
    public int snowMaxLayers = 4;

    public boolean dunesEnabled = true;
    public int duneRadius = 48;
    public int duneAttempts = 24;
    public int duneHop = 3;
    public int duneRepose = 3;
    public long windSeed = 20260101L;

    public boolean disastersEnabled = true;
    public double quakesPerDay = 4.0;
    public boolean avalanchesEnabled = true;
    public double avalanchesPerDay = 3.0;
    public boolean wildfireNatural = false;
    public double wildfiresPerDay = 1.0;
    public boolean allowDisasterCommands = true;

    public boolean climateEnabled = true;
    public int climateRadius = 192;
    public int climateAttempts = 10;
    public double climateSpeed = 2.0;
    public boolean climateTrees = true;
    public boolean cloudParticles = true;
    public double cloudDensity = 1.0;
    public boolean rainFarmland = true;

    public boolean villagesEnabled = true;
    public double villageSpeed = 1.0;
    public int villageMaxHouses = 40;
    public boolean villageWall = true;
    public int villageWallMinBeds = 24;
    public boolean villageGuards = true;
    public double meteorChance = 0.1;
    public boolean traderBetterOffers = true;
    public boolean hamletsEnabled = true;
    public double hamletChance = 0.6;
    public boolean temperature = true;
    public boolean treeFelling = true;
    public boolean waterfalls = true;
    public boolean riverCurrent = true;
    public boolean ruinsEnabled = true;
    public double ruinChance = 0.5;
    public boolean wardensEnabled = true;
    public boolean warsEnabled = true;
    public int warDistance = 320;

    public static MathcraftConfig load(Path file) {
        MathcraftConfig c = new MathcraftConfig();
        Properties p = new Properties();
        if (Files.exists(file)) {
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                p.load(r);
            } catch (IOException | IllegalArgumentException e) {
                return c;
            }
        }
        c.seasonsEnabled = bool(p, "seasons_enabled", c.seasonsEnabled);
        c.seasonDays = clamp(integer(p, "season_days", c.seasonDays), 1, 365);
        c.seasonRadius = clamp(integer(p, "season_radius", c.seasonRadius), 8, 96);
        c.seasonAttempts = clamp(integer(p, "season_attempts_per_tick", c.seasonAttempts), 0, 200);
        c.snowMaxLayers = clamp(integer(p, "snow_max_layers", c.snowMaxLayers), 1, 6);
        c.dunesEnabled = bool(p, "dunes_enabled", c.dunesEnabled);
        c.duneRadius = clamp(integer(p, "dune_radius", c.duneRadius), 8, 96);
        c.duneAttempts = clamp(integer(p, "dune_attempts_per_tick", c.duneAttempts), 0, 400);
        c.duneHop = clamp(integer(p, "dune_hop", c.duneHop), 1, 8);
        c.duneRepose = clamp(integer(p, "dune_repose_height", c.duneRepose), 2, 6);
        c.windSeed = lng(p, "wind_seed", c.windSeed);
        c.disastersEnabled = bool(p, "disasters_enabled", c.disastersEnabled);
        c.quakesPerDay = clamp(dbl(p, "quakes_per_day", c.quakesPerDay), 0.0, 100.0);
        c.avalanchesEnabled = bool(p, "avalanches_enabled", c.avalanchesEnabled);
        c.avalanchesPerDay = clamp(dbl(p, "avalanches_per_day", c.avalanchesPerDay), 0.0, 100.0);
        c.wildfireNatural = bool(p, "wildfire_natural", c.wildfireNatural);
        c.wildfiresPerDay = clamp(dbl(p, "wildfires_per_day", c.wildfiresPerDay), 0.0, 100.0);
        c.allowDisasterCommands = bool(p, "allow_disaster_commands", c.allowDisasterCommands);
        c.climateEnabled = bool(p, "climate_enabled", c.climateEnabled);
        c.climateRadius = clamp(integer(p, "climate_radius", c.climateRadius), 64, 320);
        c.climateAttempts = clamp(integer(p, "climate_attempts_per_tick", c.climateAttempts), 0, 100);
        c.climateSpeed = clamp(dbl(p, "climate_speed", c.climateSpeed), 0.0, 20.0);
        c.climateTrees = bool(p, "climate_saplings", c.climateTrees);
        c.cloudParticles = bool(p, "cloud_particles", c.cloudParticles);
        c.cloudDensity = clamp(dbl(p, "cloud_density", c.cloudDensity), 0.0, 4.0);
        c.rainFarmland = bool(p, "rain_hydrates_farmland", c.rainFarmland);
        c.villagesEnabled = bool(p, "villages_enabled", c.villagesEnabled);
        c.villageSpeed = clamp(dbl(p, "village_growth_speed", c.villageSpeed), 0.0, 20.0);
        c.villageMaxHouses = clamp(integer(p, "village_max_houses", c.villageMaxHouses), 0, 200);
        c.villageWall = bool(p, "village_wall", c.villageWall);
        c.villageWallMinBeds = clamp(integer(p, "village_wall_min_beds", c.villageWallMinBeds), 12, 200);
        c.villageGuards = bool(p, "village_guards", c.villageGuards);
        c.meteorChance = Math.max(0.0, Math.min(1.0, dbl(p, "meteor_chance_per_night", c.meteorChance)));
        c.traderBetterOffers = bool(p, "trader_better_offers", c.traderBetterOffers);
        c.hamletsEnabled = bool(p, "hamlets_enabled", c.hamletsEnabled);
        c.hamletChance = clamp(dbl(p, "hamlet_chance", c.hamletChance), 0.0, 1.0);
        c.temperature = bool(p, "temperature", c.temperature);
        c.treeFelling = bool(p, "tree_felling", c.treeFelling);
        c.waterfalls = bool(p, "waterfalls", c.waterfalls);
        c.riverCurrent = bool(p, "river_current", c.riverCurrent);
        c.ruinsEnabled = bool(p, "ruins_enabled", c.ruinsEnabled);
        c.ruinChance = clamp(dbl(p, "ruin_chance", c.ruinChance), 0.0, 1.0);
        c.wardensEnabled = bool(p, "wardens_enabled", c.wardensEnabled);
        c.warsEnabled = bool(p, "wars_enabled", c.warsEnabled);
        c.warDistance = clamp(integer(p, "war_distance", c.warDistance), 100, 1000);
        save(file, c);
        return c;
    }

    private static void save(Path file, MathcraftConfig c) {
        String text = String.join("\n",
                "# Mathcraft - Einstellungen",
                "",
                "# Jahreszeiten (Winter: Eis auf flachem Wasser und Schnee, Frühling/Sommer: Tauwetter)",
                "# Die Jahreszeit wird auch bei seasons_enabled=false mitgezählt; der Schalter steuert nur Schnee und Eis.",
                "seasons_enabled=" + c.seasonsEnabled,
                "# Spieltage pro Jahreszeit (ein Jahr = 4 Jahreszeiten)",
                "season_days=" + c.seasonDays,
                "# Radius um jeden Spieler, in dem sich die Jahreszeit auswirkt (Blöcke)",
                "season_radius=" + c.seasonRadius,
                "# Wie viele zufällige Stellen pro Tick und Spieler verändert werden",
                "season_attempts_per_tick=" + c.seasonAttempts,
                "# Wie hoch sich der Schnee im Winter stapelt (Schichten, 1 bis 6). Ab 3 Schichten können Lawinen abgehen.",
                "snow_max_layers=" + c.snowMaxLayers,
                "",
                "# Wandernde Wüste (Wind trägt Sandblöcke ab und legt sie windabwärts wieder ab)",
                "dunes_enabled=" + c.dunesEnabled,
                "dune_radius=" + c.duneRadius,
                "# Sandkörner pro Tick und Spieler bei Windstärke 1",
                "dune_attempts_per_tick=" + c.duneAttempts,
                "# Sprungweite eines Sandblocks in Blöcken",
                "dune_hop=" + c.duneHop,
                "# Ab diesem Höhenunterschied zum Nachbarn rutscht Sand ab",
                "dune_repose_height=" + c.duneRepose,
                "# Startwert für den Wind (gleicher Wert = gleicher Windverlauf)",
                "wind_seed=" + c.windSeed,
                "",
                "# Katastrophen: Erdbeben mit Nachbeben, Lawinen, Flutwelle, Waldbrand",
                "disasters_enabled=" + c.disastersEnabled,
                "# Durchschnittliche Erdbeben pro Spieltag (nach Gutenberg-Richter: meist klein, selten groß)",
                "quakes_per_day=" + c.quakesPerDay,
                "# Natürliche Lawinen im Winter pro Spieler und Spieltag (braucht Schnee und Hang)",
                "avalanches_enabled=" + c.avalanchesEnabled,
                "avalanches_per_day=" + c.avalanchesPerDay,
                "# Natürliche Waldbrände bei Trockenheit (Sommer, kein Regen). Standardmäßig aus, weil Feuer Bauten zerstören kann.",
                "wildfire_natural=" + c.wildfireNatural,
                "wildfires_per_day=" + c.wildfiresPerDay,
                "# Ob /mathcraft quake, avalanche, wave und fire benutzt werden dürfen (auf Servern am besten ausschalten)",
                "allow_disaster_commands=" + c.allowDisasterCommands,
                "# Wahrscheinlichkeit für einen Meteorschauer je Nacht (0 = nie). Braucht disasters_enabled=true.",
                "meteor_chance_per_night=" + c.meteorChance,
                "",
                "# Klima: Der Hauptwind treibt Feuchtigkeit übers Land. Berge halten sie auf (Regen am Hang, Regenschatten dahinter).",
                "# Davon hängen Wolken und die Landschaft ab: feucht = grüner, trocken = Gras wird zu Erde, dann zu Sand.",
                "climate_enabled=" + c.climateEnabled,
                "# Wie weit um jeden Spieler das Klima berechnet wird (Blöcke). Berge außerhalb der geladenen Welt zählen nicht.",
                "climate_radius=" + c.climateRadius,
                "# Wie viele Stellen pro Tick und Spieler auf Landschaftswandel geprüft werden (0 = Landschaft bleibt wie sie ist)",
                "climate_attempts_per_tick=" + c.climateAttempts,
                "# Tempo des Landschaftswandels (1 = langsam, 2 = Standard, 5 = schnell)",
                "climate_speed=" + c.climateSpeed,
                "# Ob auf der feuchten Seite auch Eichen- und Birkensetzlinge wachsen",
                "climate_saplings=" + c.climateTrees,
                "# Wolken und Regen als Partikel (nur Anzeige, ändert nichts am Land)",
                "cloud_particles=" + c.cloudParticles,
                "# Wie dicht die Wolken sind (1 = Standard; bei schwachem Rechner kleiner stellen)",
                "cloud_density=" + c.cloudDensity,
                "# Regen befeuchtet Ackerland unter freiem Himmel auf der Regenseite von Bergen",
                "rain_hydrates_farmland=" + c.rainFarmland,
                "# Hinweis: Schnee und Regen hängen vom Klima ab (Schnee hinter Bergen bleibt aus, an Hängen und auf Gipfeln",
                "# fällt mehr). Bei climate_enabled=false schneit es im Winter überall gleich stark.",
                "",
                "# Wachsende Dörfer: Jede Glocke macht ein Dorf. Pro Spieltag ziehen Bewohner zu und, wenn der Wohnraum knapp wird,",
                "# baut das Dorf ein neues Haus (nur, wenn ein Spieler in der Nähe ist). Der Zustand steht im Weltordner.",
                "villages_enabled=" + c.villagesEnabled,
                "# Wachstumstempo (1 = Standard, 0 = Dörfer wachsen nicht mehr, 5 = fünfmal so schnell)",
                "village_growth_speed=" + c.villageSpeed,
                "# Wie viele Häuser der Mod pro Dorf höchstens baut",
                "village_max_houses=" + c.villageMaxHouses,
                "# Ab genug Betten bekommt ein Dorf eine Stadtmauer mit Toren, Ecktürmen und Treppen",
                "village_wall=" + c.villageWall,
                "# Ab so vielen Betten ist ein Dorf eine Stadt (mindestens 12)",
                "village_wall_min_beds=" + c.villageWallMinBeds,
                "# Ritter, Bogenschützen und ein Hauptmann als Wächter für Städte mit Mauer",
                "village_guards=" + c.villageGuards,
                "# Der wandernde Händler bekommt Rabatt und zusätzliche Angebote (je größer das nächste Dorf, desto besser)",
                "trader_better_offers=" + c.traderBetterOffers,
                "",
                "# Weiler auf dem Land: Bauernhöfe mit Feldern abseits der Dörfer",
                "hamlets_enabled=" + c.hamletsEnabled,
                "# Anteil der Regionen (192 x 192 Blöcke), die einen Weiler bekommen, wenn sich ein Platz findet (0 bis 1)",
                "hamlet_chance=" + c.hamletChance,
                "",
                "# Kälte und Hitze für Spieler im Überlebensmodus (Feuer, Häuser, Wasser und Leder helfen)",
                "temperature=" + c.temperature,
                "",
                "# Physik: Bäume kippen um (Schleichen baut nur einen Block ab), Wasserfälle sprudeln, Flüsse strömen",
                "tree_felling=" + c.treeFelling,
                "waterfalls=" + c.waterfalls,
                "river_current=" + c.riverCurrent,
                "",
                "# Ruinen in der Wildnis: zerstörte Türme, Festungen und Burgen mit Schätzen und Zombies",
                "ruins_enabled=" + c.ruinsEnabled,
                "# Anteil der Regionen (416 x 416 Blöcke), die eine Ruine bekommen (0 bis 1)",
                "ruin_chance=" + c.ruinChance,
                "# Ob im Verlies großer Burgen ein Warden erscheint (sehr gefährlich)",
                "wardens_enabled=" + c.wardensEnabled,
                "",
                "# Krieg zwischen Städten mit Mauer, die nah beieinander liegen (nur Wächter kämpfen)",
                "wars_enabled=" + c.warsEnabled,
                "# So weit dürfen die Städte höchstens auseinander liegen (Blöcke)",
                "war_distance=" + c.warDistance,
                "");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // Konfiguration ist optional; ohne Schreibrecht laufen einfach die Standardwerte.
        }
    }

    private static boolean bool(Properties p, String key, boolean def) {
        String v = p.getProperty(key);
        if (v == null) {
            return def;
        }
        // Nur "true" und "false" gelten. Ein Tippfehler schaltet nichts ab, sondern lässt den Standardwert.
        String t = v.trim().toLowerCase(java.util.Locale.ROOT);
        return t.equals("true") ? true : (t.equals("false") ? false : def);
    }

    private static int integer(Properties p, String key, int def) {
        try {
            String v = p.getProperty(key);
            return v == null ? def : Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static long lng(Properties p, String key, long def) {
        try {
            String v = p.getProperty(key);
            return v == null ? def : Long.parseLong(v.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static double dbl(Properties p, String key, double def) {
        try {
            String v = p.getProperty(key);
            double d = v == null ? def : Double.parseDouble(v.trim());
            return Double.isNaN(d) ? def : d;
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
