package dev.mathcraft.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Die Angebote des wandernden Händlers. Reine Mathematik, kennt kein Minecraft.
 *
 * <p>Jede Ware hat einen Grundwert in Smaragden. Ein Angebot ist nur dann "fair", wenn Wert gegen Wert getauscht
 * wird. Der Händler gibt dem Spieler einen Rabatt, der von drei Dingen abhängt:
 * <ul>
 *   <li>von der Größe des nächsten Dorfes (in einer Stadt zahlt und verkauft er besser),</li>
 *   <li>von der Marktlage des Tages (schwankt leicht mit der Zeit),</li>
 *   <li>vom Zufall.</li>
 * </ul>
 * Dazu kommen Saisonware, ein Ankauf-Angebot (der Händler kauft dem Spieler Waren für Smaragde ab)
 * und mit etwas Glück ein seltenes Schnäppchen.
 */
public final class TraderMarket {
    private TraderMarket() {
    }

    /** Waren, mit Grundwert in Smaragden je Stück. */
    public enum Good {
        EMERALD("Smaragd", 1.0),
        IRON_INGOT("Eisenbarren", 0.45),
        GOLD_INGOT("Goldbarren", 0.7),
        LAPIS("Lapislazuli", 0.25),
        REDSTONE("Redstone", 0.2),
        COAL("Kohle", 0.12),
        LEATHER("Leder", 0.3),
        STRING("Faden", 0.12),
        BONE_MEAL("Knochenmehl", 0.15),
        WHEAT("Weizen", 0.08),
        GOLDEN_CARROT("Goldene Karotte", 0.8),
        SLIME_BALL("Schleimball", 0.5),
        SADDLE("Sattel", 6.0),
        NAME_TAG("Namensschild", 4.0),
        EXPERIENCE_BOTTLE("Erfahrungsfläschchen", 3.0),
        ENDER_PEARL("Enderperle", 4.0),
        DIAMOND("Diamant", 7.0),
        GOLDEN_APPLE("Goldener Apfel", 9.0),
        TOTEM("Totem der Unsterblichkeit", 24.0),
        MELON_SLICE("Melonenscheibe", 0.1),
        HONEY_BOTTLE("Honigflasche", 0.6),
        APPLE("Apfel", 0.15),
        PUMPKIN("Kürbis", 0.4),
        SWEET_BERRIES("Süßbeeren", 0.1),
        BLUE_ICE("Blaues Eis", 0.8),
        MELON_SEEDS("Melonenkerne", 0.1),
        PUMPKIN_SEEDS("Kürbiskerne", 0.1);

        private final String germanName;
        private final double unitValue;

        Good(String germanName, double unitValue) {
            this.germanName = germanName;
            this.unitValue = unitValue;
        }

        public String germanName() {
            return germanName;
        }

        public double unitValue() {
            return unitValue;
        }
    }

    /**
     * Erfahrungswert, mit dem der Mod seine Ankauf-Angebote kennzeichnet. So erkennt er einen Händler, den er schon
     * verbessert hat, ohne Entity-Tags zu brauchen. Kein anderes Angebot des Mods benutzt diesen Wert.
     */
    public static final int MARKER_XP = 7;

    /** Ein Angebot: Der Spieler zahlt {@code payCount} mal {@code pay} und bekommt {@code giveCount} mal {@code give}. */
    public record Deal(Good give, int giveCount, Good pay, int payCount, int maxUses, int xp) {
    }

    private record Option(Good good, int[] counts) {
    }

    private static Option opt(Good g, int... counts) {
        return new Option(g, counts);
    }

    private static final List<Option> COMMON = List.of(
            opt(Good.IRON_INGOT, 4, 8, 16), opt(Good.GOLD_INGOT, 4, 8), opt(Good.LAPIS, 8, 16),
            opt(Good.REDSTONE, 8, 16), opt(Good.COAL, 16, 32), opt(Good.LEATHER, 6, 12),
            opt(Good.STRING, 16, 32), opt(Good.BONE_MEAL, 16, 32));
    private static final List<Option> UNCOMMON = List.of(
            opt(Good.GOLDEN_CARROT, 4, 8), opt(Good.SLIME_BALL, 4, 8), opt(Good.NAME_TAG, 1),
            opt(Good.SADDLE, 1), opt(Good.EXPERIENCE_BOTTLE, 1, 3), opt(Good.ENDER_PEARL, 1, 2));
    private static final List<Option> RARE = List.of(
            opt(Good.DIAMOND, 1, 2), opt(Good.GOLDEN_APPLE, 1), opt(Good.TOTEM, 1));
    private static final List<Option> BUYBACK = List.of(
            opt(Good.WHEAT, 20, 32), opt(Good.COAL, 24, 32), opt(Good.IRON_INGOT, 4, 8),
            opt(Good.GOLD_INGOT, 3, 6), opt(Good.LEATHER, 8, 12));

    private static List<Option> seasonal(Season s) {
        return switch (s) {
            case SPRING -> List.of(opt(Good.MELON_SEEDS, 16, 32), opt(Good.PUMPKIN_SEEDS, 16, 32),
                    opt(Good.HONEY_BOTTLE, 2, 4));
            case SUMMER -> List.of(opt(Good.MELON_SLICE, 16, 32), opt(Good.HONEY_BOTTLE, 2, 4));
            case AUTUMN -> List.of(opt(Good.APPLE, 8, 16), opt(Good.PUMPKIN, 4, 8),
                    opt(Good.SWEET_BERRIES, 16, 32));
            case WINTER -> List.of(opt(Good.COAL, 32, 64), opt(Good.BLUE_ICE, 2, 4));
        };
    }

    /** Marktlage des Tages: schwankt leicht zwischen etwa -0,08 und +0,08 (positiv = günstiger für den Spieler). */
    public static double marketFactor(long day) {
        return Math.sin(day * 0.9) * 0.05 + Math.sin(day * 2.3 + 1.0) * 0.03;
    }

    /** Rabatt (0 bis 0,6) auf den fairen Preis. {@code tier}: 0 = kein oder winziges Dorf, 1 = Dorf, 2 = Stadt. */
    public static double discount(int tier, long day, RandomGenerator rng) {
        int t = clampTier(tier);
        double d = 0.15 + 0.10 * t + marketFactor(day) + (rng.nextDouble() * 0.10 - 0.05);
        return Math.max(0.0, Math.min(0.6, d));
    }

    /** Wie viel mehr der Spieler für Waren beim Ankauf bekommt als sie fair wert sind. */
    public static double buybackBonus(int tier, long day, RandomGenerator rng) {
        return discount(tier, day, rng) + 0.05;
    }

    /** Zusätzliche Angebote für den Händler. Es sind 3 bis 6, in Städten mehr und bessere. */
    public static List<Deal> extras(Season season, int tier, long day, RandomGenerator rng) {
        int t = clampTier(tier);
        List<Deal> out = new ArrayList<>();
        Set<Good> used = new HashSet<>();

        Deal seasonal = sell(pick(seasonal(season), used, rng), discount(t, day, rng), 8 + rng.nextInt(9), 2, rng);
        add(out, used, seasonal);

        add(out, used, buy(pick(BUYBACK, used, rng), buybackBonus(t, day, rng), 8 + rng.nextInt(5), MARKER_XP, rng));

        double uncommonChance = 0.25 + 0.15 * t;
        for (int k = 0; k < 1 + t; k++) {
            boolean uncommon = rng.nextDouble() < uncommonChance;
            Option o = pick(uncommon ? UNCOMMON : COMMON, used, rng);
            int uses = uncommon ? 4 + rng.nextInt(5) : 8 + rng.nextInt(9);
            add(out, used, sell(o, discount(t, day, rng), uses, uncommon ? 5 : 3, rng));
        }

        if (rng.nextDouble() < 0.08 + 0.12 * t) {
            add(out, used, sell(pick(RARE, used, rng), discount(t, day, rng), 1 + rng.nextInt(3), 10, rng));
        }
        return out;
    }

    /** Wie viel Wert der Spieler bekommt, geteilt durch den Wert, den er gibt. Über 1 ist gut für ihn. */
    public static double valueRatio(Deal d) {
        return d.give().unitValue() * d.giveCount() / (d.pay().unitValue() * d.payCount());
    }

    private static void add(List<Deal> out, Set<Good> used, Deal deal) {
        out.add(deal);
        used.add(deal.give().equals(Good.EMERALD) ? deal.pay() : deal.give());
    }

    private static Option pick(List<Option> pool, Set<Good> used, RandomGenerator rng) {
        List<Option> free = new ArrayList<>();
        for (Option o : pool) {
            if (!used.contains(o.good())) {
                free.add(o);
            }
        }
        List<Option> from = free.isEmpty() ? pool : free;
        return from.get(rng.nextInt(from.size()));
    }

    /** Der Händler verkauft: der Spieler zahlt Smaragde. Der Preis wird abgerundet, mindestens 1. */
    private static Deal sell(Option o, double discount, int maxUses, int xp, RandomGenerator rng) {
        int count = o.counts()[rng.nextInt(o.counts().length)];
        double fair = o.good().unitValue() * count;
        int price = (int) Math.floor(fair * (1.0 - discount));
        price = Math.max(1, Math.min(64, price));
        return new Deal(o.good(), count, Good.EMERALD, price, maxUses, xp);
    }

    /** Der Händler kauft: der Spieler gibt Ware und bekommt Smaragde. Die Summe wird aufgerundet. */
    private static Deal buy(Option o, double bonus, int maxUses, int xp, RandomGenerator rng) {
        int count = o.counts()[rng.nextInt(o.counts().length)];
        double fair = o.good().unitValue() * count;
        int gain = (int) Math.ceil(fair * (1.0 + bonus));
        gain = Math.max(1, Math.min(64, gain));
        return new Deal(Good.EMERALD, gain, o.good(), count, maxUses, xp);
    }

    private static int clampTier(int tier) {
        return Math.max(0, Math.min(2, tier));
    }
}
