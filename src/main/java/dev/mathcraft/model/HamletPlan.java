package dev.mathcraft.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;

/**
 * Weiler auf dem Land wie im Mittelalter: ein paar Bauernhäuser um einen Brunnen, dazu Scheune, Felder und ein
 * Viehpferch. Reine Mathematik, kennt kein Minecraft.
 *
 * <p>Richtungen wie in {@link HouseBlueprint}: 0 = Norden, 1 = Osten, 2 = Süden, 3 = Westen.
 */
public final class HamletPlan {
    private HamletPlan() {
    }

    /** Die Welt ist in Felder dieser Größe geteilt, jedes hat höchstens einen Weiler. */
    public static final int REGION = 192;
    /** Kein Teil eines Weilers liegt weiter als so weit von seiner Mitte. */
    public static final int HALF_SIZE = 26;
    /** So weit weg von Dörfern (Glocken) liegt ein Weiler mindestens. */
    public static final int VILLAGE_DISTANCE = 112;
    /** So viele Stellen werden je Region probiert. */
    public static final int CANDIDATES = 5;

    public enum Kind { WELL, HOUSE, BARN, FIELD, PEN }

    /** Ein Teil des Weilers: Mitte relativ zum Brunnen und Richtung, in die Tür, Tor oder offene Seite schaut. */
    public record Part(Kind kind, int dx, int dz, int facing) {
        /** Halbe Ausdehnung {hx, hz}. */
        public int[] reach() {
            return switch (kind) {
                case HOUSE -> HouseBlueprint.reach(facing);
                case BARN -> (facing & 1) == 0 ? new int[]{3, 2} : new int[]{2, 3};
                case FIELD -> new int[]{4, 3};
                case PEN -> new int[]{3, 3};
                case WELL -> new int[]{1, 1};
            };
        }
    }

    /** Eine mögliche Stelle für den Weiler. */
    public record Site(int x, int z) {
    }

    public enum Mat {
        DIRT, FARMLAND, WATER, WHEAT, CARROTS, POTATOES, FENCE, GATE, STONE, POST, PLANKS, SLAB,
        HAY, BARREL, COMPOSTER, TORCH
    }

    public record Cell(int dx, int dy, int dz, Mat mat, int facing) {
    }

    private static SplittableRandom random(long seed, int rx, int rz) {
        return new SplittableRandom(seed ^ (rx * 341873128712L) ^ (rz * 132897987541L) ^ 0x57EAD5L);
    }

    /** Hat diese Region einen Weiler? Für denselben Welt-Seed immer dieselbe Antwort. */
    public static boolean hasHamlet(long seed, int rx, int rz, double chance) {
        return random(seed, rx, rz).nextDouble() < chance;
    }

    /** Die {@code attempt}-te mögliche Stelle in der Region, immer ganz innerhalb der Region. */
    public static Optional<Site> candidate(long seed, int rx, int rz, int attempt) {
        if (attempt < 0 || attempt >= CANDIDATES) {
            return Optional.empty();
        }
        SplittableRandom r = random(seed, rx, rz);
        r.nextDouble();
        int span = REGION - 2 * HALF_SIZE;
        int x = 0;
        int z = 0;
        for (int i = 0; i <= attempt; i++) {
            x = rx * REGION + HALF_SIZE + r.nextInt(span);
            z = rz * REGION + HALF_SIZE + r.nextInt(span);
        }
        return Optional.of(new Site(x, z));
    }

    /** Die Teile eines Weilers. 2 oder 3 Höfe, 1 oder 2 Felder, eine Scheune, meistens ein Pferch. */
    public static List<Part> parts(long seed) {
        SplittableRandom r = new SplittableRandom(seed);
        boolean mirror = r.nextBoolean();
        List<Part> base = new ArrayList<>();
        base.add(new Part(Kind.WELL, 0, 0, 0));
        base.add(new Part(Kind.HOUSE, -12, -10, 2));
        base.add(new Part(Kind.HOUSE, 12, -10, 2));
        if (r.nextBoolean()) {
            base.add(new Part(Kind.HOUSE, -14, 4, 1));
        }
        base.add(new Part(Kind.BARN, 13, 4, 3));
        base.add(new Part(Kind.FIELD, -10, 17, 0));
        if (r.nextInt(4) != 0) {
            base.add(new Part(Kind.FIELD, 8, 17, 0));
        }
        if (r.nextInt(4) != 0) {
            base.add(new Part(Kind.PEN, 0, -20, 2));
        }
        List<Part> out = new ArrayList<>();
        for (Part p : base) {
            int jx = p.kind() == Kind.WELL ? 0 : r.nextInt(3) - 1;
            int jz = p.kind() == Kind.WELL ? 0 : r.nextInt(3) - 1;
            int facing = mirror && (p.facing() & 1) == 1 ? (p.facing() + 2) % 4 : p.facing();
            out.add(new Part(p.kind(), (mirror ? -p.dx() : p.dx()) + jx, p.dz() + jz, facing));
        }
        return out;
    }

    /** Bausteine eines Teils relativ zu seiner Mitte; {@code dy = 0} ist der erste Block über dem Boden. */
    public static List<Cell> cells(Part part, long seed) {
        return switch (part.kind()) {
            case WELL -> well();
            case BARN -> barn(part.facing());
            case FIELD -> field(seed + part.dx() * 31L + part.dz());
            case PEN -> pen();
            case HOUSE -> List.of();
        };
    }

    private static List<Cell> well() {
        List<Cell> out = new ArrayList<>();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                boolean middle = x == 0 && z == 0;
                out.add(new Cell(x, -3, z, Mat.STONE, 0));
                out.add(new Cell(x, -2, z, middle ? Mat.WATER : Mat.STONE, 0));
                out.add(new Cell(x, -1, z, middle ? Mat.WATER : Mat.STONE, 0));
                if (!middle) {
                    out.add(new Cell(x, 0, z, Mat.STONE, 0));
                }
                out.add(new Cell(x, 3, z, Mat.SLAB, 0));
            }
        }
        for (int x : new int[]{-1, 1}) {
            out.add(new Cell(x, 1, 0, Mat.FENCE, 0));
            out.add(new Cell(x, 2, 0, Mat.FENCE, 0));
        }
        return out;
    }

    private static List<Cell> barn(int facing) {
        List<Cell> local = new ArrayList<>();
        for (int x = -3; x <= 3; x++) {
            for (int z = -2; z <= 2; z++) {
                local.add(new Cell(x, -1, z, Mat.DIRT, 0));
                for (int y = 0; y <= 2; y++) {
                    boolean post = (x == -3 || x == 0 || x == 3) && (z == -2 || z == 2);
                    if (post) {
                        local.add(new Cell(x, y, z, Mat.POST, 0));
                    } else if (z == 2 || Math.abs(x) == 3) {
                        local.add(new Cell(x, y, z, Mat.PLANKS, 0));
                    }
                }
                local.add(new Cell(x, 3, z, Mat.SLAB, 0));
            }
        }
        local.add(new Cell(-2, 0, 1, Mat.HAY, 0));
        local.add(new Cell(-1, 0, 1, Mat.HAY, 0));
        local.add(new Cell(-2, 1, 1, Mat.HAY, 0));
        local.add(new Cell(-2, 0, 0, Mat.HAY, 0));
        local.add(new Cell(2, 0, 1, Mat.BARREL, 0));
        local.add(new Cell(2, 0, 0, Mat.COMPOSTER, 0));
        local.add(new Cell(1, 0, 1, Mat.TORCH, 0));
        return rotate(local, facing);
    }

    private static List<Cell> field(long seed) {
        SplittableRandom r = new SplittableRandom(seed);
        Mat crop = switch (r.nextInt(4)) {
            case 0 -> Mat.CARROTS;
            case 1 -> Mat.POTATOES;
            default -> Mat.WHEAT;
        };
        List<Cell> out = new ArrayList<>();
        for (int x = -4; x <= 4; x++) {
            for (int z = -3; z <= 3; z++) {
                boolean rim = Math.abs(x) == 4 || Math.abs(z) == 3;
                out.add(new Cell(x, -2, z, Mat.DIRT, 0));
                if (rim) {
                    out.add(new Cell(x, -1, z, Mat.DIRT, 0));
                    out.add(new Cell(x, 0, z, x == 0 && z == -3 ? Mat.GATE : Mat.FENCE, 0));
                } else if (z == 0) {
                    out.add(new Cell(x, -1, z, Mat.WATER, 0));
                } else {
                    out.add(new Cell(x, -1, z, Mat.FARMLAND, 0));
                    // Die Zahl im Feld facing ist hier die Wuchsstufe.
                    out.add(new Cell(x, 0, z, crop, 2 + r.nextInt(6)));
                }
            }
        }
        return out;
    }

    private static List<Cell> pen() {
        List<Cell> out = new ArrayList<>();
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                out.add(new Cell(x, -1, z, Mat.DIRT, 0));
                if (Math.abs(x) == 3 || Math.abs(z) == 3) {
                    out.add(new Cell(x, 0, z, x == 0 && z == 3 ? Mat.GATE : Mat.FENCE, 0));
                }
            }
        }
        out.add(new Cell(-2, 0, -2, Mat.HAY, 0));
        return out;
    }

    private static List<Cell> rotate(List<Cell> cells, int facing) {
        int r = Math.floorMod(facing, 4);
        List<Cell> out = new ArrayList<>(cells.size());
        for (Cell c : cells) {
            int x = c.dx();
            int z = c.dz();
            for (int k = 0; k < r; k++) {
                int nx = -z;
                z = x;
                x = nx;
            }
            out.add(new Cell(x, c.dy(), z, c.mat(), c.facing()));
        }
        return out;
    }
}
