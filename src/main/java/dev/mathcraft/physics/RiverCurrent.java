package dev.mathcraft.physics;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Die Strömung der Flüsse. Sie läuft entlang des Flussbetts; die Richtung ergibt sich allein aus der Form des
 * Wassers, damit Server und Spieler immer dasselbe berechnen.
 */
public final class RiverCurrent {
    private RiverCurrent() {
    }

    private static final double PUSH = 0.008;
    private static final double MAX_SPEED = 0.11;
    private static final int LOOK = 14;

    private static boolean water(Level level, BlockPos p) {
        return level.hasChunkAt(p) && level.getFluidState(p).is(FluidTags.WATER);
    }

    /** Richtung der Strömung an dieser Stelle (Länge 1), oder {@code null}, wenn hier kein Fluss fließt. */
    public static Vec3 direction(Level level, BlockPos pos) {
        if (!water(level, pos) || !level.getBiome(pos).is(BiomeTags.IS_RIVER)) {
            return null;
        }
        // An der Oberfläche messen
        BlockPos top = pos;
        for (int i = 0; i < 12 && water(level, top.above()); i++) {
            top = top.above();
        }
        // In acht Richtungen schauen, wie weit das Wasser reicht: Die längste Achse ist der Fluss.
        int[][] axes = {{1, 0}, {2, 1}, {1, 1}, {1, 2}, {0, 1}, {-1, 2}, {-1, 1}, {-2, 1}};
        double sx = 0;
        double sz = 0;
        for (int[] a : axes) {
            double len = Math.hypot(a[0], a[1]);
            int reach = 0;
            for (int sign = -1; sign <= 1; sign += 2) {
                for (int d = 1; d <= LOOK; d++) {
                    int x = (int) Math.round(sign * d * a[0] / len);
                    int z = (int) Math.round(sign * d * a[1] / len);
                    if (!water(level, top.offset(x, 0, z))) {
                        break;
                    }
                    reach++;
                }
            }
            // Doppelter Winkel, damit sich Hin- und Rückrichtung nicht aufheben
            double angle = 2 * Math.atan2(a[1], a[0]);
            double weight = (double) reach * reach;
            sx += weight * Math.cos(angle);
            sz += weight * Math.sin(angle);
        }
        if (sx * sx + sz * sz < 1) {
            return null;
        }
        double angle = Math.atan2(sz, sx) / 2;
        double x = Math.cos(angle);
        double z = Math.sin(angle);
        // Alle Flüsse fließen grob nach Südosten.
        if (x * 0.8 + z * 0.6 < 0) {
            x = -x;
            z = -z;
        }
        return new Vec3(x, 0, z);
    }

    /** Schiebt ein Ding im Fluss ein Stück mit, aber nie schneller als die Strömung selbst. */
    public static void push(Entity entity) {
        if (!entity.isInWater()) {
            return;
        }
        BlockPos pos = BlockPos.containing(entity.getX(), entity.getY() + 0.1, entity.getZ());
        Vec3 flow = direction(entity.level(), pos);
        if (flow == null) {
            return;
        }
        Vec3 v = entity.getDeltaMovement();
        if (v.x * flow.x + v.z * flow.z < MAX_SPEED) {
            entity.setDeltaMovement(v.add(flow.x * PUSH, 0, flow.z * PUSH));
        }
    }
}
