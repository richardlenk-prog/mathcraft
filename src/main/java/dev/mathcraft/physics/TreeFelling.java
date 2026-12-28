package dev.mathcraft.physics;

import dev.mathcraft.Mathcraft;
import dev.mathcraft.village.Terrain;
import dev.mathcraft.world.GameTags;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Wer einen Baum unten abbaut, bringt ihn zu Fall: Der Stamm kippt um, die Krone zerfällt. */
public final class TreeFelling {
    private TreeFelling() {
    }

    /** So lange nach dem Fällen beginnen die Blätter zu zerfallen. */
    private static final int LEAF_DELAY = 30;

    private record Crown(ServerLevel level, List<BlockPos> leaves, long start) {
    }

    private static final List<Crown> CROWNS = new ArrayList<>();

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            // Wer schleicht, baut nur den einen Block ab.
            if (Mathcraft.config.treeFelling && world instanceof ServerLevel level && !player.isShiftKeyDown()
                    && state.is(GameTags.LOGS) && state.hasProperty(RotatedPillarBlock.AXIS)
                    && state.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y) {
                fell(level, pos.immutable(), player.getDirection());
            }
        });
    }

    public static void reset() {
        CROWNS.clear();
    }

    private static void fell(ServerLevel level, BlockPos cut, Direction away) {
        // Alle Stämme oberhalb des Schnitts, die zu einem gewachsenen Baum gehören
        Set<BlockPos> logs = new HashSet<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 0; dy <= 1; dy++) {
                    BlockPos p = cut.offset(dx, dy, dz);
                    if (!logs.contains(p) && level.getBlockState(p).is(GameTags.LOGS)) {
                        for (BlockPos log : Terrain.tree(level, p)) {
                            if (log.getY() > cut.getY()) {
                                logs.add(log);
                            }
                        }
                    }
                }
            }
        }
        if (logs.isEmpty()) {
            return;
        }
        // Die ganze Krone: alle Blätter, die über andere Blätter mit diesen Stämmen verbunden sind
        Set<BlockPos> leaves = new HashSet<>();
        List<BlockPos> edge = new ArrayList<>(logs);
        for (int step = 0; step < LeavesBlock.DECAY_DISTANCE + 1 && !edge.isEmpty(); step++) {
            List<BlockPos> next = new ArrayList<>();
            for (BlockPos from : edge) {
                for (Direction d : Direction.values()) {
                    BlockPos p = from.relative(d);
                    if (natural(level.getBlockState(p)) && leaves.add(p)) {
                        next.add(p);
                    }
                }
            }
            edge = next;
        }
        List<BlockPos> ordered = new ArrayList<>(logs);
        ordered.sort(Comparator.comparingInt(BlockPos::getY));
        List<BlockState> states = ordered.stream().map(level::getBlockState).toList();
        for (BlockPos p : ordered) {
            level.removeBlock(p, false);
        }
        // Der Stamm legt sich in Blickrichtung des Spielers flach auf den Boden.
        int length = 1;
        for (int i = 0; i < ordered.size(); i++) {
            BlockState lying = states.get(i).setValue(RotatedPillarBlock.AXIS, away.getAxis());
            BlockPos target = null;
            if (length <= ordered.size()) {
                BlockPos along = cut.relative(away, length);
                for (int up = 4; up >= -4; up--) {
                    BlockPos p = along.above(up);
                    if (level.getBlockState(p).canBeReplaced() || natural(level.getBlockState(p))) {
                        target = p;
                    } else if (target != null) {
                        break;
                    }
                }
            }
            if (target == null) {
                // Kein Platz zum Hinlegen: als Gegenstand fallen lassen
                net.minecraft.world.level.block.Block.popResource(level, ordered.get(i),
                        new net.minecraft.world.item.ItemStack(states.get(i).getBlock()));
                continue;
            }
            // Je weiter oben im Baum, desto höher beginnt der Sturz
            BlockPos start = target.above(Math.min(length, 6));
            while (start.getY() > target.getY() && !level.getBlockState(start).canBeReplaced()
                    && !natural(level.getBlockState(start))) {
                start = start.below();
            }
            // Blätter in der Fallbahn brechen weg, sonst bliebe der Stamm oben in der Krone liegen.
            for (BlockPos p = start; p.getY() >= target.getY(); p = p.below()) {
                if (natural(level.getBlockState(p))) {
                    level.destroyBlock(p, true);
                }
            }
            FallingBlockEntity.fall(level, start, lying);
            length++;
        }
        level.playSound(null, cut, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 0.7f, 0.6f);
        CROWNS.add(new Crown(level, new ArrayList<>(leaves), level.getGameTime() + LEAF_DELAY));
    }

    private static boolean natural(BlockState s) {
        return s.is(GameTags.LEAVES) && s.hasProperty(BlockStateProperties.PERSISTENT)
                && !s.getValue(BlockStateProperties.PERSISTENT);
    }

    /** Lässt die Blätter gefällter Bäume nach und nach zerfallen, sofern kein anderer Stamm sie hält. */
    public static void tick(ServerLevel level) {
        long time = level.getGameTime();
        CROWNS.removeIf(crown -> {
            if (crown.level() != level || time < crown.start() || time % 2 != 0) {
                return false;
            }
            int broken = 0;
            var it = crown.leaves().iterator();
            while (it.hasNext() && broken < 12) {
                BlockPos p = it.next();
                BlockState s = level.getBlockState(p);
                if (!level.hasChunkAt(p) || !natural(s)) {
                    it.remove();
                } else if (s.getValue(LeavesBlock.DISTANCE) == LeavesBlock.DECAY_DISTANCE) {
                    level.destroyBlock(p, true);
                    it.remove();
                    broken++;
                }
            }
            // Nach zehn Sekunden hängt der Rest an einem anderen Baum.
            return crown.leaves().isEmpty() || time > crown.start() + 200;
        });
    }
}
