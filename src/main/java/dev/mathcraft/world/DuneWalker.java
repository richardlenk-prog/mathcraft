package dev.mathcraft.world;

import dev.mathcraft.model.DuneModel;
import dev.mathcraft.model.Wind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Überträgt das {@link DuneModel} auf die echte Welt: Der Wind trägt Sandblöcke von der Oberfläche
 * ab und legt sie windabwärts wieder ab. Es wird nie Sand erzeugt oder vernichtet, nur versetzt.
 * Nur dicke Sandflächen (oben und darunter Sand) zählen als Düne, damit dünne Sand-Bauwerke in Ruhe bleiben.
 */
public final class DuneWalker {
    private DuneWalker() {
    }

    /** Höhe für nicht geladene Chunks: absichtlich riesig, damit dort nie etwas abgetragen oder abgelegt wird. */
    private static final int UNLOADED = Integer.MAX_VALUE / 2;

    public static void apply(ServerLevel level, DuneModel model, Wind.State wind, int centreX, int centreZ,
                             int radius, int attempts, RandomGenerator rng) {
        int n = (int) Math.floor(attempts * wind.strength() + rng.nextDouble());
        if (n <= 0) {
            return;
        }
        WorldField field = new WorldField(level);
        for (int i = 0; i < n; i++) {
            int x = centreX + rng.nextInt(2 * radius + 1) - radius;
            int z = centreZ + rng.nextInt(2 * radius + 1) - radius;
            Optional<DuneModel.Move> move = model.saltate(field, x, z, wind.dirX(), wind.dirZ(), rng);
            if (move.isEmpty() || !field.apply(move.get())) {
                continue;
            }
            field.settle(model, move.get().toX(), move.get().toZ());
            field.settle(model, move.get().fromX(), move.get().fromZ());
        }
    }

    private static boolean isSandBlock(BlockState state) {
        return state.is(Blocks.SAND) || state.is(Blocks.RED_SAND);
    }

    private static final class WorldField implements DuneModel.Field {
        private final ServerLevel level;

        WorldField(ServerLevel level) {
            this.level = level;
        }

        private boolean loaded(int x, int z) {
            return level.hasChunkAt(new BlockPos(x, 64, z));
        }

        @Override
        public int height(int x, int z) {
            if (!loaded(x, z)) {
                return UNLOADED;
            }
            return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        }

        @Override
        public boolean isSand(int x, int z) {
            if (!loaded(x, z)) {
                return false;
            }
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            BlockPos top = new BlockPos(x, h - 1, z);
            return isSandBlock(level.getBlockState(top)) && isSandBlock(level.getBlockState(top.below()));
        }

        /** Setzt einen Zug um. Gibt false zurück, wenn die Welt ihn nicht erlaubt (dann bleibt alles unverändert). */
        boolean apply(DuneModel.Move m) {
            if (!loaded(m.fromX(), m.fromZ()) || !loaded(m.toX(), m.toZ())) {
                return false;
            }
            int fromHeight = level.getHeight(Heightmap.Types.MOTION_BLOCKING, m.fromX(), m.fromZ());
            BlockPos from = new BlockPos(m.fromX(), fromHeight - 1, m.fromZ());
            BlockState fromState = level.getBlockState(from);
            if (!isSandBlock(fromState)) {
                return false;
            }
            int toHeight = level.getHeight(Heightmap.Types.MOTION_BLOCKING, m.toX(), m.toZ());
            BlockPos place = new BlockPos(m.toX(), toHeight, m.toZ());
            BlockPos support = place.below();
            BlockState supportState = level.getBlockState(support);
            if (!level.getBlockState(place).isAir()
                    || !level.getFluidState(support).isEmpty()
                    || !supportState.isFaceSturdy(level, support, Direction.UP)) {
                return false;
            }
            level.setBlock(from, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(place, fromState.getBlock().defaultBlockState(), Block.UPDATE_ALL);
            return true;
        }

        /** Lässt zu steilen Sand abrutschen, höchstens ein paar Schritte weit. */
        void settle(DuneModel model, int x, int z) {
            for (int i = 0; i < 4; i++) {
                Optional<DuneModel.Move> slide = model.relax(this, x, z);
                if (slide.isEmpty() || !apply(slide.get())) {
                    return;
                }
                x = slide.get().toX();
                z = slide.get().toZ();
            }
        }
    }
}
