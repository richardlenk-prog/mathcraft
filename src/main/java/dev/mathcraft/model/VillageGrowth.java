package dev.mathcraft.model;

import java.util.random.RandomGenerator;

/**
 * Wachstum eines Dorfes. Reine Mathematik, kennt kein Minecraft.
 *
 * <p>Das Modell ist eine Mischung aus Zuwanderung und Wohnungsbau, wie bei einer echten Siedlung:
 * <ul>
 *   <li>Jeder Dorfbewohner erwirtschaftet jeden Tag Wohlstand. Im Winter ist es weniger, in der Erntezeit mehr.</li>
 *   <li>Solange Betten frei sind, ziehen neue Bewohner zu. Je voller das Dorf im Verhältnis zu seiner
 *       Tragfähigkeit ist, desto seltener (logistisches Wachstum: erst schnell, dann langsamer).</li>
 *   <li>Wird der Wohnraum knapp, bauen die Bewohner ein Haus. Es kostet Wohlstand, und jedes weitere Haus
 *       ist teurer als das vorige.</li>
 * </ul>
 */
public final class VillageGrowth {
    private VillageGrowth() {
    }

    /** Größenstufe eines Dorfes. */
    public enum Tier {
        WEILER("Weiler"),
        DORF("Dorf"),
        STADT("Stadt");

        private final String germanName;

        Tier(String germanName) {
            this.germanName = germanName;
        }

        public String germanName() {
            return germanName;
        }
    }

    /** Unter so vielen Betten ist es nur ein Weiler. */
    public static final int HAMLET_BEDS = 8;
    /** Kleinster erlaubter Wert für die Betten-Schwelle der Stadt. */
    public static final int MIN_CITY_BEDS = 12;
    /** Höchstens so viele Häuser pro Tag. */
    public static final int MAX_HOUSES_PER_DAY = 1;
    /** Jedes vom Mod gebaute Haus hat so viele Betten. */
    public static final int BEDS_PER_HOUSE = 2;
    /** Start-Betten, die zur Tragfähigkeit zählen (vorhandene Dorfhäuser). */
    private static final int BASE_CAPACITY = 8;

    public static Tier tier(int beds, int cityBeds) {
        int city = Math.max(MIN_CITY_BEDS, cityBeds);
        if (beds >= city) {
            return Tier.STADT;
        }
        if (beds >= HAMLET_BEDS) {
            return Tier.DORF;
        }
        return Tier.WEILER;
    }

    /** Einstellungen des Wachstums. */
    public record Params(double incomePerVillager, double baseCost, double costPerHouse,
                         double immigrationChance, int maxImmigrantsPerDay, int maxHouses) {
        public static Params defaults(int maxHouses) {
            return new Params(0.35, 4.0, 1.0, 0.45, 2, Math.max(0, maxHouses));
        }

        /** Bewohner, bei denen das Dorf "voll" ist: Anfangsbetten plus alle Häuser, die gebaut werden dürfen. */
        public int capacity() {
            return BASE_CAPACITY + BEDS_PER_HOUSE * maxHouses;
        }
    }

    /** Erntezeit bringt mehr, Winter weniger. */
    public static double seasonFactor(Season s) {
        return switch (s) {
            case SPRING -> 1.2;
            case SUMMER -> 1.0;
            case AUTUMN -> 1.1;
            case WINTER -> 0.5;
        };
    }

    /** Was das nächste Haus kostet, wenn schon {@code houses} Häuser gebaut wurden. */
    public static double houseCost(Params p, int houses) {
        return p.baseCost() + p.costPerHouse() * Math.max(0, houses);
    }

    /** Ergebnis eines Tages. */
    public record Result(double prosperity, int immigrants, boolean buildHouse) {
    }

    /**
     * Rechnet einen Tag.
     *
     * @param speed      Wachstumstempo (1 = Standard)
     * @param beds       vorhandene Betten im Dorf
     * @param villagers  aktuelle Dorfbewohner
     * @param houses     bisher vom Mod gebaute Häuser
     * @param prosperity bisher angesparter Wohlstand
     */
    public static Result day(Params p, Season season, double speed, int beds, int villagers, int houses,
                             double prosperity, RandomGenerator rng) {
        double sp = Math.max(0.0, speed);
        if (villagers <= 0 || sp == 0.0) {
            return new Result(prosperity, 0, false);
        }
        double sf = seasonFactor(season);
        double pros = prosperity + p.incomePerVillager() * villagers * sp * sf;

        int freeBeds = beds - villagers;
        int immigrants = 0;
        if (freeBeds > 0) {
            double room = Math.max(0.0, 1.0 - (double) villagers / Math.max(1, p.capacity()));
            double chance = Math.min(0.95, p.immigrationChance() * sp * sf * room);
            int tries = Math.min(freeBeds, p.maxImmigrantsPerDay());
            for (int k = 0; k < tries; k++) {
                if (rng.nextDouble() < chance) {
                    immigrants++;
                }
            }
        }

        boolean build = false;
        int population = villagers + immigrants;
        if (houses < p.maxHouses() && beds - population <= 1) {
            double cost = houseCost(p, houses);
            if (pros >= cost) {
                build = true;
                pros -= cost;
            }
        }
        double cap = 4.0 * houseCost(p, houses);
        return new Result(Math.min(pros, cap), immigrants, build);
    }

    /** Je so viele Bewohner gibt es einen Ritter und einen Bogenschützen. */
    public static final int VILLAGERS_PER_PAIR = 5;
    /** Je so viele Ritter und Schützen zusammen gibt es einen Hauptmann. */
    public static final int GUARDS_PER_CAPTAIN = 10;

    /** Zahl der Ritter und ebenso der Bogenschützen. */
    public static int pairsWanted(int villagers) {
        return Math.max(0, villagers / VILLAGERS_PER_PAIR);
    }

    public static int captainsWanted(int villagers) {
        return 2 * pairsWanted(villagers) / GUARDS_PER_CAPTAIN;
    }
}
