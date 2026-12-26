package dev.mathcraft.disaster;

import dev.mathcraft.world.GameTags;
import dev.mathcraft.model.MeteorShower;
import dev.mathcraft.village.VillageService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** Meteore: ein Feuerschweif am Himmel, dann ein kleiner Krater mit Magma und manchmal Roheisen. */
public final class Meteors {
    private Meteors() {
    }

    private static final int FALL_TICKS = 40;

    private static final class Meteor {
        private final int x;
        private final int z;
        private final int radius;
        private int delay;
        private int age;

        private Meteor(int x, int z, int radius, int delay) {
            this.x = x;
            this.z = z;
            this.radius = radius;
            this.delay = delay;
        }
    }

    private static final List<Meteor> ACTIVE = new ArrayList<>();

    public static void reset() {
        ACTIVE.clear();
    }

    /** Startet einen Schauer rund um eine Stelle. */
    public static void shower(ServerLevel level, BlockPos around, RandomGenerator rng) {
        int count = MeteorShower.count(rng);
        for (int i = 0; i < count; i++) {
            int[] o = MeteorShower.offset(rng);
            ACTIVE.add(new Meteor(around.getX() + o[0], around.getZ() + o[1], MeteorShower.radius(rng),
                    i * 30 + rng.nextInt(30)));
        }
        Messages.broadcast(level, "Ein Meteorschauer geht nieder!");
    }

    static void tick(ServerLevel level, RandomGenerator rng) {
        for (var it = ACTIVE.iterator(); it.hasNext(); ) {
            Meteor m = it.next();
            if (m.delay-- > 0) {
                continue;
            }
            // Nie in ungeladene Gebiete und nie in ein Dorf.
            if (!level.hasChunkAt(new BlockPos(m.x, 64, m.z))
                    || VillageService.nearest(new BlockPos(m.x, 64, m.z)) != null) {
                it.remove();
                continue;
            }
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, m.x, m.z);
            double left = 1.0 - (double) m.age / FALL_TICKS;
            level.sendParticles(ParticleTypes.FLAME, m.x + left * 30, ground + left * 50, m.z, 20, 0.4, 0.4, 0.4, 0.02);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, m.x + left * 33, ground + left * 55, m.z, 6, 0.6, 0.6, 0.6, 0.01);
            if (++m.age >= FALL_TICKS) {
                impact(level, m, ground, rng);
                it.remove();
            }
        }
    }

    private static void impact(ServerLevel level, Meteor m, int ground, RandomGenerator rng) {
        int r = m.radius;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -r; dy <= r; dy++) {
                    if (dx * dx + dy * dy * 2 + dz * dz > r * r) {
                        continue;
                    }
                    BlockPos pos = new BlockPos(m.x + dx, ground - 1 + dy, m.z + dz);
                    if (natural(level.getBlockState(pos))) {
                        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
        BlockPos core = new BlockPos(m.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, m.x, m.z) - 1, m.z);
        if (natural(level.getBlockState(core))) {
            boolean iron = rng.nextDouble() < 0.1 * r;
            level.setBlockAndUpdate(core, (iron ? Blocks.RAW_IRON_BLOCK : Blocks.MAGMA_BLOCK).defaultBlockState());
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, m.x + 0.5, ground, m.z + 0.5, 1, 0, 0, 0, 0);
        level.playSound(null, core, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 4.0f, 0.7f);
    }

    /** Nur gewachsener Boden und Pflanzen, damit Bauwerke stehen bleiben. */
    private static boolean natural(BlockState s) {
        return !s.isAir() && (GameTags.isSoil(s) || s.is(GameTags.SAND) || s.is(GameTags.BASE_STONE)
                || s.is(GameTags.LEAVES) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.GRAVEL) || s.is(Blocks.SNOW));
    }
}
