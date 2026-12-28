package dev.mathcraft.physics;

import dev.mathcraft.config.MathcraftConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Sprudelnde Wasserfälle und sichtbar fließende Flüsse in der Nähe der Spieler. */
public final class WaterEffects {
    private WaterEffects() {
    }

    private static final int SAMPLES = 700;
    private static final int RANGE = 32;
    private static final int MIN_HEIGHT = 3;

    /** Fußpunkte gefundener Wasserfälle mit ihrer Höhe. */
    private static final Map<BlockPos, Integer> FALLS = new HashMap<>();
    private static final Random RANDOM = new Random();

    public static void reset() {
        FALLS.clear();
    }

    public static int knownFalls() {
        return FALLS.size();
    }

    public static void tick(ServerLevel level, List<ServerPlayer> players, long time, MathcraftConfig cfg) {
        if (cfg.waterfalls) {
            if (time % 10 == 3) {
                FALLS.keySet().removeIf(p -> !level.hasChunkAt(p) || height(level, p) < MIN_HEIGHT
                        || players.stream().allMatch(pl -> pl.blockPosition().distSqr(p) > 72 * 72));
                for (ServerPlayer player : players) {
                    search(level, player.blockPosition());
                }
            }
            if (time % 3 == 0) {
                FALLS.forEach((p, h) -> splash(level, p, h, time));
            }
        }
        if (cfg.riverCurrent) {
            for (ServerPlayer player : players) {
                AABB around = player.getBoundingBox().inflate(40, 16, 40);
                // Spieler und was sie selbst steuern, bewegt ihr eigenes Spiel.
                for (Entity e : level.getEntitiesOfClass(Entity.class, around,
                        x -> !(x instanceof ServerPlayer) && x.getControllingPassenger() == null && x.isInWater())) {
                    if (e.getId() % players.size() == players.indexOf(player) % players.size()) {
                        RiverCurrent.push(e);
                    }
                }
                if (time % 8 == 0) {
                    ripples(level, player.blockPosition());
                }
            }
        }
    }

    private static void search(ServerLevel level, BlockPos center) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < SAMPLES && FALLS.size() < 60; i++) {
            p.set(center.getX() + RANDOM.nextInt(2 * RANGE) - RANGE, center.getY() + RANDOM.nextInt(48) - 24,
                    center.getZ() + RANDOM.nextInt(2 * RANGE) - RANGE);
            if (!level.hasChunkAt(p) || !falling(level, p)) {
                continue;
            }
            BlockPos foot = p.immutable();
            for (int d = 0; d < 64 && falling(level, foot.below()); d++) {
                foot = foot.below();
            }
            if (height(level, foot) >= MIN_HEIGHT) {
                FALLS.put(foot, height(level, foot));
            }
        }
    }

    private static boolean falling(ServerLevel level, BlockPos p) {
        FluidState f = level.getFluidState(p);
        return f.is(FluidTags.WATER) && !f.isSource() && f.getAmount() == 8;
    }

    private static int height(ServerLevel level, BlockPos foot) {
        int h = 0;
        while (h < 64 && falling(level, foot.above(h))) {
            h++;
        }
        return h;
    }

    private static void splash(ServerLevel level, BlockPos p, int height, long time) {
        double x = p.getX() + 0.5;
        double y = p.getY() + 0.3;
        double z = p.getZ() + 0.5;
        int power = Math.min(12, height);
        level.sendParticles(ParticleTypes.SPLASH, x, y + 0.5, z, 3 + power, 0.6, 0.15, 0.6, 0.1);
        level.sendParticles(ParticleTypes.CLOUD, x, y, z, 1 + power / 4, 0.6, 0.2, 0.6, 0.02);
        level.sendParticles(ParticleTypes.BUBBLE_POP, x, y + 0.4, z, 2, 0.5, 0.2, 0.5, 0.05);
        if (time % 30 == 0) {
            level.playSound(null, p, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS,
                    Math.min(2.0f, 0.5f + height / 8f), 0.8f);
        }
    }

    /** Schaumflocken, die auf dem Fluss in Fließrichtung treiben. */
    private static void ripples(ServerLevel level, BlockPos center) {
        for (int i = 0; i < 40; i++) {
            BlockPos p = new BlockPos(center.getX() + RANDOM.nextInt(48) - 24, center.getY() + RANDOM.nextInt(9) - 6,
                    center.getZ() + RANDOM.nextInt(48) - 24);
            if (!level.getBlockState(p.above()).isAir()) {
                continue;
            }
            Vec3 flow = RiverCurrent.direction(level, p);
            if (flow != null) {
                // Anzahl 0: Die Abstände werden zur Bewegungsrichtung.
                level.sendParticles(ParticleTypes.CLOUD, p.getX() + RANDOM.nextDouble(), p.getY() + 0.95,
                        p.getZ() + RANDOM.nextDouble(), 0, flow.x, 0, flow.z, 0.09);
            }
        }
    }
}
