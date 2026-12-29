package dev.mathcraft.world;

import dev.mathcraft.config.MathcraftConfig;
import dev.mathcraft.model.Season;
import dev.mathcraft.model.Temperature;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Kälte und Hitze für Spieler. Beides baut sich langsam auf und lässt sich leicht vermeiden. */
public final class TemperatureService {
    private TemperatureService() {
    }

    private static final Map<UUID, Integer> BODY = new HashMap<>();

    public static void reset() {
        BODY.clear();
    }

    public static int body(ServerPlayer player) {
        return BODY.getOrDefault(player.getUUID(), 0);
    }

    public static void tick(ServerLevel level, List<ServerPlayer> players, long time, Season season,
                            MathcraftConfig cfg) {
        if (!cfg.temperature) {
            return;
        }
        if (time % 20 != 11) {
            // Raureif am Bildschirmrand: jeden Tick nachlegen, sonst flackert er.
            for (ServerPlayer player : players) {
                if (!player.isCreative() && !player.isSpectator()) {
                    frost(player, body(player));
                }
            }
            return;
        }
        Season s = cfg.seasonsEnabled ? season : null;
        for (ServerPlayer player : players) {
            if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
                BODY.remove(player.getUUID());
                continue;
            }
            int before = body(player);
            double felt = felt(level, player, s);
            int now = Temperature.step(before, felt);
            BODY.put(player.getUUID(), now);
            react(level, player, time, before, now);
        }
    }

    /** Gefühlte Temperatur dort, wo der Spieler steht. */
    public static double felt(ServerLevel level, ServerPlayer player, Season season) {
        BlockPos pos = player.blockPosition();
        boolean sheltered = !level.canSeeSky(pos.above());
        int leather = 0;
        int metal = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET}) {
            ItemStack item = player.getItemBySlot(slot);
            if (item.is(Items.LEATHER_HELMET) || item.is(Items.LEATHER_CHESTPLATE) || item.is(Items.LEATHER_LEGGINGS)
                    || item.is(Items.LEATHER_BOOTS)) {
                leather++;
            } else if (!item.isEmpty() && !item.is(Items.ELYTRA)) {
                metal++;
            }
        }
        return Temperature.felt(new Temperature.Surroundings(
                level.getBiome(pos).value().getBaseTemperature(), season, level.isDarkOutside(), pos.getY(),
                level.isRainingAt(pos), sheltered, sheltered && pos.getY() < 55,
                level.getFluidState(pos).is(FluidTags.WATER), heat(level, pos), leather, metal));
    }

    /** Wärme oder Kälte aus der unmittelbaren Umgebung. */
    private static double heat(ServerLevel level, BlockPos center) {
        double warm = 0;
        double cold = 0;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-4, -2, -4), center.offset(4, 2, 4))) {
            BlockState b = level.getBlockState(p);
            double near = 1.0 - Math.sqrt(p.distSqr(center)) / 7.0;
            if (near <= 0) {
                continue;
            }
            if (b.is(Blocks.LAVA)) {
                warm = Math.max(warm, 30 * near);
            } else if (b.is(Blocks.FIRE) || b.is(Blocks.SOUL_FIRE)
                    || (b.is(Blocks.CAMPFIRE) || b.is(Blocks.SOUL_CAMPFIRE) || b.is(Blocks.FURNACE)
                    || b.is(Blocks.SMOKER) || b.is(Blocks.BLAST_FURNACE))
                    && b.getValue(BlockStateProperties.LIT)) {
                warm = Math.max(warm, 32 * near);
            } else if (b.is(Blocks.ICE) || b.is(Blocks.PACKED_ICE) || b.is(Blocks.BLUE_ICE)) {
                cold = Math.max(cold, 6 * near);
            }
        }
        return warm - cold;
    }

    private static void react(ServerLevel level, ServerPlayer player, long time, int before, int now) {
        int strength = Math.abs(now);
        boolean cold = now < 0;
        if (strength < Temperature.FEEL) {
            if (Math.abs(before) >= Temperature.FEEL) {
                say(player, "Dir geht es wieder gut.");
            }
            return;
        }
        boolean danger = strength >= Temperature.DANGER;
        if (cold) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, true, false, true));
            frost(player, now);
        } else {
            player.causeFoodExhaustion(danger ? 0.5f : 0.2f);
            if (danger) {
                player.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 60, 0, true, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, true, false, true));
            }
        }
        // Kälte und Hitze allein bringen niemanden um.
        if (danger && time % 80 == 11 && player.getHealth() > 4) {
            player.hurtServer(level, cold ? level.damageSources().freeze() : level.damageSources().dryOut(), 1.0f);
        }
        boolean worse = Math.abs(before) < Temperature.FEEL
                || (danger && Math.abs(before) < Temperature.DANGER);
        if (worse || time % 100 == 11) {
            say(player, cold ? (danger ? "❄ Du erfrierst! Ans Feuer oder ins Haus!" : "❄ Dir ist kalt. Feuer, Haus oder Lederkleidung helfen.")
                    : (danger ? "☀ Hitzschlag! Ab in den Schatten oder ins Wasser!" : "☀ Dir ist heiß. Schatten und Wasser kühlen."));
        }
    }

    /** Je kälter, desto dichter (nie so viel, dass das Spiel selbst Schaden macht). */
    private static void frost(ServerPlayer player, int body) {
        if (body <= -Temperature.FEEL) {
            player.setTicksFrozen(Math.max(player.getTicksFrozen(), Math.min(130, 30 - body)));
        }
    }

    private static void say(ServerPlayer player, String text) {
        player.connection.send(new ClientboundSetActionBarTextPacket(Component.literal(text)));
    }
}
