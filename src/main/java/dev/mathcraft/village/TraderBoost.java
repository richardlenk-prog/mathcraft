package dev.mathcraft.village;

import dev.mathcraft.Mathcraft;
import dev.mathcraft.model.Season;
import dev.mathcraft.model.TraderMarket;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/**
 * Bessere Angebote für den wandernden Händler. Sobald ein Händler in die Welt kommt, bekommt er:
 * <ul>
 *   <li>einen Rabatt auf seine normalen Angebote,</li>
 *   <li>3 bis 6 zusätzliche Angebote aus {@link TraderMarket}: Saisonware, einen Ankauf für Smaragde und je nach Größe
 *       des nächsten Dorfes bessere Waren bis hin zu Schnäppchen.</li>
 * </ul>
 * Einen schon verbesserten Händler erkennt der Mod an einem Angebot mit {@link TraderMarket#MARKER_XP} Erfahrung
 * und behandelt ihn nicht noch einmal.
 */
public final class TraderBoost {
    private TraderBoost() {
    }

    private static final RandomGenerator RNG = new SplittableRandom();

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register(TraderBoost::onLoad);
    }

    private static void onLoad(Entity entity, ServerLevel world) {
        if (!Mathcraft.config.traderBetterOffers || !(entity instanceof WanderingTrader trader)) {
            return;
        }
        boost(world, trader);
    }

    private static void boost(ServerLevel world, WanderingTrader trader) {
        var offers = trader.getOffers();
        for (MerchantOffer offer : offers) {
            if (offer.getXp() == TraderMarket.MARKER_XP) {
                return;
            }
        }
        long day = world.getGameTime() / Season.TICKS_PER_DAY;
        Season season = Season.at(world.getGameTime(), Mathcraft.config.seasonDays).season();
        int tier = VillageService.tierNear(world, trader.blockPosition());

        double discount = TraderMarket.discount(tier, day, RNG);
        for (MerchantOffer offer : offers) {
            int base = offer.getBaseCostA().getCount();
            int cut = (int) Math.floor(base * discount);
            if (cut > 0) {
                offer.addToSpecialPriceDiff(-cut);
            }
        }
        for (TraderMarket.Deal deal : TraderMarket.extras(season, tier, day, RNG)) {
            offers.add(new MerchantOffer(
                    new ItemCost(item(deal.pay()), deal.payCount()),
                    new ItemStack(item(deal.give()), deal.giveCount()),
                    deal.maxUses(), deal.xp(), 0.0f));
        }
    }

    private static Item item(TraderMarket.Good good) {
        return switch (good) {
            case EMERALD -> Items.EMERALD;
            case IRON_INGOT -> Items.IRON_INGOT;
            case GOLD_INGOT -> Items.GOLD_INGOT;
            case LAPIS -> Items.LAPIS_LAZULI;
            case REDSTONE -> Items.REDSTONE;
            case COAL -> Items.COAL;
            case LEATHER -> Items.LEATHER;
            case STRING -> Items.STRING;
            case BONE_MEAL -> Items.BONE_MEAL;
            case WHEAT -> Items.WHEAT;
            case GOLDEN_CARROT -> Items.GOLDEN_CARROT;
            case SLIME_BALL -> Items.SLIME_BALL;
            case SADDLE -> Items.SADDLE;
            case NAME_TAG -> Items.NAME_TAG;
            case EXPERIENCE_BOTTLE -> Items.EXPERIENCE_BOTTLE;
            case ENDER_PEARL -> Items.ENDER_PEARL;
            case DIAMOND -> Items.DIAMOND;
            case GOLDEN_APPLE -> Items.GOLDEN_APPLE;
            case TOTEM -> Items.TOTEM_OF_UNDYING;
            case MELON_SLICE -> Items.MELON_SLICE;
            case HONEY_BOTTLE -> Items.HONEY_BOTTLE;
            case APPLE -> Items.APPLE;
            case PUMPKIN -> Items.PUMPKIN;
            case SWEET_BERRIES -> Items.SWEET_BERRIES;
            case BLUE_ICE -> Items.BLUE_ICE;
            case MELON_SEEDS -> Items.MELON_SEEDS;
            case PUMPKIN_SEEDS -> Items.PUMPKIN_SEEDS;
        };
    }
}
