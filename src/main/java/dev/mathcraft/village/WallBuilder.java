package dev.mathcraft.village;

import dev.mathcraft.world.GameTags;
import dev.mathcraft.model.VillageRegistry;
import dev.mathcraft.model.WallPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Plant die Stadtmauer. Die Mauer folgt dem Gelände: Jede Säule steht auf dem Boden an ihrer Stelle. Bäume im Weg
 * werden überbaut, Wasser wird durchwatet, feste Blöcke (zum Beispiel ein Haus) bleiben stehen und werden Teil der Mauer.
 */
final class WallBuilder {
    private WallBuilder() {
    }

    /** Die Bauarbeiten für die Mauer, oder leer, wenn Teile des Gebiets noch nicht geladen sind. */
    static Optional<List<BuildQueue.Placement>> plan(ServerLevel level, VillageRegistry.Village village, int radius,
                                                     Palette palette) {
        List<WallPlan.Column> columns = WallPlan.columns(radius);
        for (WallPlan.Column c : columns) {
            if (!level.hasChunkAt(new BlockPos(village.x + c.dx(), 64, village.z + c.dz()))) {
                return Optional.empty();
            }
        }
        List<WallPlan.Ramp> ramps = WallPlan.ramps(radius);
        for (WallPlan.Ramp r : ramps) {
            if (!level.hasChunkAt(new BlockPos(village.x + r.dx(), 64, village.z + r.dz()))) {
                return Optional.empty();
            }
        }

        List<BuildQueue.Placement> out = new ArrayList<>();
        for (WallPlan.Column c : columns) {
            int x = village.x + c.dx();
            int z = village.z + c.dz();
            int[] gw = ground(level, x, z);
            int g = gw[0];
            int extra = gw[1];
            if (c.part() == WallPlan.Part.TOWER) {
                int centre = radius - WallPlan.TOWER_CENTRE;
                int level0 = ground(level, village.x + Integer.signum(c.dx()) * centre,
                        village.z + Integer.signum(c.dz()) * centre)[0];
                // Lücke unter dem Boden bis zum Gelände auffüllen
                for (int y = g; y < level0; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (canReplace(level.getBlockState(pos))) {
                        out.add(new BuildQueue.Placement(pos, palette.rampFill()));
                    }
                }
                extra = Math.max(0, extra + g - level0);
                g = level0;
            }
            int top = c.height() - 1 + extra;
            for (int idx = 0; idx <= top + (c.merlon() ? 1 : 0); idx++) {
                BlockPos pos = new BlockPos(x, g + idx, z);
                BlockState current = level.getBlockState(pos);
                if (idx < c.openHeight()) {
                    // Tordurchgang freihalten
                    // Im Turm wird auch gewachsener Boden weggeräumt, damit das Zimmer frei ist.
                    boolean soil = c.part() == WallPlan.Part.TOWER && (GameTags.isSoil(current)
                            || current.is(GameTags.SAND) || current.is(GameTags.BASE_STONE));
                    if (!current.isAir() && (soil || canReplace(current))) {
                        out.add(new BuildQueue.Placement(pos, palette.air()));
                    }
                    continue;
                }
                if (!canReplace(current)) {
                    continue;
                }
                int topIndex = c.merlon() ? top + 1 : top;
                out.add(new BuildQueue.Placement(pos, palette.wall(c.part(), idx, topIndex, x, g + idx, z)));
            }
            if (c.openHeight() > 0) {
                BlockPos floor = new BlockPos(x, g - 1, z);
                if (GameTags.isSoil(level.getBlockState(floor))) {
                    out.add(new BuildQueue.Placement(floor, palette.path()));
                }
            }
            // Fackeln auf dem Wehrgang, damit dort nichts spawnt
            if (c.part() == WallPlan.Part.MIDDLE && c.openHeight() == 0 && Math.floorMod(c.dx() + c.dz(), 8) == 0) {
                BlockPos above = new BlockPos(x, g + top + 1, z);
                if (level.getBlockState(above).isAir()) {
                    out.add(new BuildQueue.Placement(above, palette.torch()));
                }
            }
        }

        // Treppen zum Wehrgang. Alle Stufen einer Treppe beziehen sich auf den Boden der Mauer neben der obersten Stufe.
        for (int side = 0; side < 4; side++) {
            WallPlan.Ramp first = ramps.get(side);
            int[] vec = dirVector(first.facing());
            int[] wallGround = ground(level, village.x + first.dx() + vec[0], village.z + first.dz() + vec[1]);
            int base = wallGround[0];
            for (WallPlan.Ramp ramp : ramps) {
                if (ramp.facing() != first.facing()) {
                    continue;
                }
                int x = village.x + ramp.dx();
                int z = village.z + ramp.dz();
                int groundHere = ground(level, x, z)[0];
                for (int y = groundHere; y < base + ramp.stairIndex(); y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (canReplace(level.getBlockState(pos))) {
                        out.add(new BuildQueue.Placement(pos, palette.rampFill()));
                    }
                }
                BlockPos stairPos = new BlockPos(x, base + ramp.stairIndex(), z);
                if (canReplace(level.getBlockState(stairPos))) {
                    out.add(new BuildQueue.Placement(stairPos, palette.rampStair(ramp.facing())));
                }
            }
        }

        // Schmuck kommt nach der Mauer: Die Sortierung nach Höhe ist stabil, so steht die Stütze zuerst.
        for (WallPlan.Deco d : WallPlan.decorations(radius)) {
            int x = village.x + d.dx();
            int z = village.z + d.dz();
            if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
                continue;
            }
            int g = ground(level, village.x + d.supportDx(), village.z + d.supportDz())[0];
            BlockPos pos = new BlockPos(x, g + d.index(), z);
            if (canReplace(level.getBlockState(pos))) {
                out.add(new BuildQueue.Placement(pos, palette.deco(d.kind(), d.facing())));
            }
        }

        out.sort(Comparator.comparingInt(p -> p.pos().getY()));
        return Optional.of(out);
    }

    private static int[] dirVector(int facing) {
        return switch (((facing % 4) + 4) % 4) {
            case 0 -> new int[]{0, -1};
            case 1 -> new int[]{1, 0};
            case 2 -> new int[]{0, 1};
            default -> new int[]{-1, 0};
        };
    }

    /**
     * Bodenhöhe an einer Stelle. Gibt {Höhe des ersten freien Blocks über dem echten Boden, Tiefe des Wassers darüber} zurück.
     * Stämme und Laub zählen nicht als Boden (die Mauer ersetzt sie), Wasser wird durchwatet.
     */
    static int[] ground(ServerLevel level, int x, int z) {
        int g = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        int water = 0;
        for (int i = 0; i < 16; i++) {
            BlockState below = level.getBlockState(new BlockPos(x, g - 1, z));
            if (!below.getFluidState().isEmpty()) {
                water++;
                g--;
            } else if (below.is(GameTags.LOGS) || below.is(GameTags.LEAVES)) {
                g--;
            } else {
                break;
            }
        }
        return new int[]{g, water};
    }

    /** Was die Mauer überbauen darf: Luft, Pflanzen, Blumen, Nutzpflanzen, Schnee, Laub, Stämme und Wasser. Alles andere bleibt. */
    static boolean canReplace(BlockState s) {
        return s.isAir() || s.canBeReplaced() || s.is(GameTags.LEAVES) || s.is(GameTags.LOGS)
                || s.is(GameTags.FLOWERS) || s.is(GameTags.SAPLINGS) || s.is(GameTags.CROPS)
                || !s.getFluidState().isEmpty();
    }
}
