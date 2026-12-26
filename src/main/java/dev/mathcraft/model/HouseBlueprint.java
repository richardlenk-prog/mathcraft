package dev.mathcraft.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Bauplan eines kleinen Hauses (7 x 5 Blöcke, Satteldach, zwei Betten, ein Arbeitsblock).
 * Reine Mathematik, kennt kein Minecraft. Die Zellen liegen relativ zur Hausmitte; {@code dy = 0} ist der
 * erste freie Block über dem Boden, der Fußboden liegt bei {@code dy = -1}.
 *
 * <p>Richtungen: 0 = Norden (-z), 1 = Osten (+x), 2 = Süden (+z), 3 = Westen (-x).
 * Das Haus ist so gezeichnet, dass die Tür nach Norden schaut ({@code rot = 0}); mit {@code rot} wird es im
 * Uhrzeigersinn gedreht, sodass die Tür in Richtung {@code rot} schaut.
 */
public final class HouseBlueprint {
    private HouseBlueprint() {
    }

    public static final int WIDTH = 7;
    public static final int DEPTH = 5;
    /** Höchster benutzter Index (Dachfirst). */
    public static final int TOP = 5;

    public enum Kind {
        FLOOR, FOUNDATION, WALL, CORNER, GLASS, DOOR_LOWER, DOOR_UPPER, BED_FOOT, BED_HEAD, WORK, TORCH,
        ROOF_STAIR, ROOF_BLOCK, GABLE, PATH
    }

    /** Eine Zelle. {@code facing} ist nur für Treppen, Betten und Türen wichtig. */
    public record Cell(int dx, int dy, int dz, Kind kind, int facing) {
    }

    /** Richtungsvektor (dx, dz) einer Himmelsrichtung. */
    public static int[] vector(int facing) {
        return switch (((facing % 4) + 4) % 4) {
            case 0 -> new int[]{0, -1};
            case 1 -> new int[]{1, 0};
            case 2 -> new int[]{0, 1};
            default -> new int[]{-1, 0};
        };
    }

    /** Halbe Ausdehnung des Bereichs, den ein Haus samt Dachüberstand belegt: {hx, hz}. */
    public static int[] reach(int rot) {
        return (rot & 1) == 0 ? new int[]{4, 3} : new int[]{3, 4};
    }

    /** Fenster in Augenhöhe: vorne links und rechts von der Tür, hinten in der Mitte, seitlich in der Mitte. */
    private static boolean isWindow(int x, int z) {
        if (z == 0) {
            return x == 1 || x == 5;
        }
        if (z == DEPTH - 1) {
            return x == 3;
        }
        return z == 2 && (x == 0 || x == WIDTH - 1);
    }

    public static List<Cell> cells(int rot) {
        List<Cell> local = new ArrayList<>();
        for (int z = 0; z < DEPTH; z++) {
            for (int x = 0; x < WIDTH; x++) {
                boolean rim = x == 0 || x == WIDTH - 1 || z == 0 || z == DEPTH - 1;
                boolean corner = (x == 0 || x == WIDTH - 1) && (z == 0 || z == DEPTH - 1);
                local.add(new Cell(x, -1, z, rim ? Kind.FOUNDATION : Kind.FLOOR, 0));
                if (!rim) {
                    continue;
                }
                for (int y = 0; y <= 2; y++) {
                    Kind kind = corner ? Kind.CORNER : Kind.WALL;
                    if (z == 0 && x == 3 && y == 0) {
                        kind = Kind.DOOR_LOWER;
                    } else if (z == 0 && x == 3 && y == 1) {
                        kind = Kind.DOOR_UPPER;
                    } else if (y == 1 && isWindow(x, z)) {
                        kind = Kind.GLASS;
                    }
                    local.add(new Cell(x, y, z, kind, 0));
                }
            }
        }
        // Innenraum: zwei Betten (Fußende, dann Kopfende Richtung Süden), Arbeitsblock, zwei Fackeln.
        local.add(new Cell(1, 0, 2, Kind.BED_FOOT, 2));
        local.add(new Cell(1, 0, 3, Kind.BED_HEAD, 2));
        local.add(new Cell(5, 0, 2, Kind.BED_FOOT, 2));
        local.add(new Cell(5, 0, 3, Kind.BED_HEAD, 2));
        local.add(new Cell(3, 0, 3, Kind.WORK, 0));
        local.add(new Cell(2, 0, 1, Kind.TORCH, 0));
        local.add(new Cell(4, 0, 1, Kind.TORCH, 0));

        // Satteldach: Firstrichtung entlang x, mit einem Block Überstand rundherum.
        int[] rowZ = {-1, 0, 1, 2, 3, 4, 5};
        int[] rowY = {2, 3, 4, 5, 4, 3, 2};
        for (int x = -1; x <= WIDTH; x++) {
            for (int i = 0; i < rowZ.length; i++) {
                if (i == 3) {
                    local.add(new Cell(x, rowY[i], rowZ[i], Kind.ROOF_BLOCK, 0));
                } else {
                    local.add(new Cell(x, rowY[i], rowZ[i], Kind.ROOF_STAIR, i < 3 ? 2 : 0));
                }
            }
        }
        // Giebel an den beiden Schmalseiten.
        for (int x : new int[]{0, WIDTH - 1}) {
            local.add(new Cell(x, 3, 1, Kind.GABLE, 0));
            local.add(new Cell(x, 3, 2, Kind.GABLE, 0));
            local.add(new Cell(x, 3, 3, Kind.GABLE, 0));
            local.add(new Cell(x, 4, 2, Kind.GABLE, 0));
        }
        // Ein Wegstück vor der Tür (liegt noch innerhalb des Bereichs, den das Dach belegt).
        local.add(new Cell(3, -1, -1, Kind.PATH, 0));

        int r = ((rot % 4) + 4) % 4;
        List<Cell> out = new ArrayList<>(local.size());
        for (Cell c : local) {
            int x = c.dx() - 3;
            int z = c.dz() - 2;
            for (int k = 0; k < r; k++) {
                int nx = -z;
                int nz = x;
                x = nx;
                z = nz;
            }
            out.add(new Cell(x, c.dy(), z, c.kind(), (c.facing() + r) % 4));
        }
        return out;
    }
}
