package dev.mathcraft.model;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Baupläne für zerstörte Wachtürme, Festungen und große Burgen. Alle Koordinaten sind relativ zur Mitte,
 * {@code dy = 0} ist der erste Block über dem Boden. Spätere Bausteine überschreiben frühere an derselben Stelle.
 */
public final class RuinPlan {
    private RuinPlan() {
    }

    public static final int REGION = 416;
    public static final int VILLAGE_DISTANCE = 112;

    public enum Kind {
        TOWER(6, "zerstörter Wachturm"), FORT(11, "zerfallene Festung"), CASTLE(21, "Burgruine");

        public final int half;
        public final String germanName;

        Kind(int half, String germanName) {
            this.half = half;
            this.germanName = germanName;
        }
    }

    public enum Mat {
        WALL, FLOOR, PLANKS, PILLAR, RUBBLE, COBWEB, LANTERN, SOUL_LANTERN, IRON_BARS, BOOKSHELF, AIR, LADDER,
        CHEST_RUIN, CHEST_CASTLE, CHEST_TREASURE, SPAWNER, DEEP_WALL, DEEP_FLOOR, SCULK
    }

    public record Cell(int dx, int dy, int dz, Mat mat, int facing) {
    }

    /** Eine Stelle relativ zur Mitte, an der Monster erscheinen. */
    public record Spot(int dx, int dy, int dz) {
    }

    public record Design(List<Cell> cells, List<Spot> zombies, Spot warden) {
    }

    /** Welche Ruine eine Region bekommt: meist Türme, seltener Festungen und Burgen. */
    public static Kind kindFor(long seed, int rx, int rz) {
        int roll = new SplittableRandom(seed ^ (rx * 91815541L) ^ (rz * 6542989L) ^ 0xCA57L).nextInt(10);
        return roll < 4 ? Kind.TOWER : roll < 7 ? Kind.FORT : Kind.CASTLE;
    }

    /** Hat diese Region eine Ruine, und wenn ja, wo soll gesucht werden? {@code null}, wenn keine. */
    public static int[] site(long seed, int rx, int rz, double chance, int attempt) {
        SplittableRandom r = new SplittableRandom(seed ^ (rx * 2654435761L) ^ (rz * 40503L) ^ 0x2011L);
        if (r.nextDouble() >= chance) {
            return null;
        }
        int margin = Kind.CASTLE.half + 8;
        int x = 0;
        int z = 0;
        for (int i = 0; i <= attempt; i++) {
            x = rx * REGION + margin + r.nextInt(REGION - 2 * margin);
            z = rz * REGION + margin + r.nextInt(REGION - 2 * margin);
        }
        return new int[]{x, z};
    }

    public static Design design(Kind kind, long seed) {
        Builder b = new Builder(seed);
        return switch (kind) {
            case TOWER -> tower(b);
            case FORT -> fort(b);
            case CASTLE -> castle(b);
        };
    }

    private static final class Builder {
        final List<Cell> cells = new ArrayList<>();
        final List<Spot> zombies = new ArrayList<>();
        final long seed;
        final SplittableRandom r;

        Builder(long seed) {
            this.seed = seed;
            this.r = new SplittableRandom(seed);
        }

        void put(int x, int y, int z, Mat mat) {
            cells.add(new Cell(x, y, z, mat, 0));
        }

        void put(int x, int y, int z, Mat mat, int facing) {
            cells.add(new Cell(x, y, z, mat, facing));
        }

        /** Wie viele Blöcke an dieser Stelle weggebrochen sind, in zusammenhängenden Flecken. */
        int damage(int x, int z, int max) {
            long h = seed ^ (Math.floorDiv(x, 3) * 73856093L) ^ (Math.floorDiv(z, 3) * 19349663L);
            SplittableRandom s = new SplittableRandom(h);
            int d = s.nextInt(max + 1);
            int jagged = new SplittableRandom(h ^ (x * 31L + z * 17L)).nextInt(2);
            return Math.min(max, d + jagged);
        }

        /** Mauersäule mit ausgefranster Krone und Schutt davor. */
        void wall(int x, int z, int height, int maxDamage) {
            int h = height - damage(x, z, maxDamage);
            for (int y = 0; y < h; y++) {
                put(x, y, z, Mat.WALL);
            }
            if (h >= height && ((x + z) & 1) == 0) {
                put(x, h, z, Mat.WALL);
            }
        }

        void floor(int x0, int z0, int x1, int z1) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    put(x, -1, z, Mat.FLOOR);
                }
            }
        }

        void rubble(int x0, int z0, int x1, int z1, int count) {
            for (int i = 0; i < count; i++) {
                put(x0 + r.nextInt(x1 - x0 + 1), 0, z0 + r.nextInt(z1 - z0 + 1), Mat.RUBBLE);
            }
        }

        /** Runder Turm mit einer Türöffnung Richtung {@code doorX/doorZ}. */
        void roundTower(int cx, int cz, int radius, int height, int maxDamage, int doorX, int doorZ) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > radius + 0.4) {
                        continue;
                    }
                    put(cx + x, -1, cz + z, Mat.FLOOR);
                    boolean ring = d > radius - 0.6;
                    boolean door = ring && x * doorX + z * doorZ >= radius - 1 && Math.abs(x * doorZ - z * doorX) == 0;
                    if (ring) {
                        int h = height - damage(cx + x, cz + z, maxDamage);
                        for (int y = 0; y < h; y++) {
                            if (door && y < 2) {
                                put(cx + x, y, cz + z, Mat.AIR);
                            } else if (y % 4 == 2 && (x == 0 || z == 0)) {
                                put(cx + x, y, cz + z, Mat.IRON_BARS);
                            } else {
                                put(cx + x, y, cz + z, Mat.WALL);
                            }
                        }
                    } else {
                        for (int y = 0; y < height; y++) {
                            put(cx + x, y, cz + z, Mat.AIR);
                        }
                    }
                }
            }
        }

        Design done(Spot warden) {
            return new Design(List.copyOf(cells), List.copyOf(zombies), warden);
        }
    }

    private static Design tower(Builder b) {
        b.roundTower(0, 0, 4, 11, 6, 0, 1);
        // halb eingestürzter Zwischenboden mit Leiter an der Nordwand
        for (int x = -2; x <= 2; x++) {
            for (int z = -3; z <= 0; z++) {
                if (x * x + z * z <= 10 && b.r.nextInt(5) != 0) {
                    b.put(x, 4, z, Mat.PLANKS);
                }
            }
        }
        for (int y = 0; y <= 4; y++) {
            b.put(0, y, -4, Mat.WALL);
            b.put(0, y, -3, Mat.LADDER, 2);
        }
        b.put(2, 0, -1, Mat.CHEST_RUIN, 3);
        b.put(-2, 5, -1, Mat.CHEST_RUIN, 1);
        b.put(-2, 0, 1, Mat.COBWEB);
        b.put(2, 0, 2, Mat.LANTERN);
        b.rubble(-6, 3, 6, 6, 14);
        return b.done(null);
    }

    private static Design fort(Builder b) {
        int h = 9;
        b.floor(-h, -h, h, h);
        for (int i = -h; i <= h; i++) {
            if (Math.abs(i) > 1) {
                b.wall(i, h, 6, 4);
            }
            b.wall(i, -h, 6, 4);
            b.wall(-h, i, 6, 4);
            b.wall(h, i, 6, 4);
        }
        b.roundTower(-h, -h, 3, 9, 4, 1, 0);
        b.roundTower(h, -h, 3, 9, 5, -1, 0);
        // Halle mit Säulen
        for (int x = -5; x <= 5; x++) {
            b.wall(x, -2, 5, 3);
        }
        for (int y = 0; y < 3; y++) {
            b.put(0, y, -2, Mat.AIR);
            b.put(1, y, -2, Mat.AIR);
        }
        for (int x : new int[]{-4, 4}) {
            for (int z : new int[]{-5, 2}) {
                for (int y = 0; y < 5 - b.damage(x, z, 3); y++) {
                    b.put(x, y, z, Mat.PILLAR);
                }
            }
        }
        b.put(0, 0, -7, Mat.CHEST_CASTLE, 2);
        b.put(-6, 0, 6, Mat.CHEST_RUIN, 1);
        b.put(1, 0, -7, Mat.LANTERN);
        b.put(5, 0, 5, Mat.SPAWNER);
        for (int i = 0; i < 10; i++) {
            b.put(b.r.nextInt(17) - 8, b.r.nextInt(3), b.r.nextBoolean() ? -8 : 8, Mat.COBWEB);
        }
        b.rubble(-7, -7, 7, 7, 30);
        b.zombies.add(new Spot(-3, 0, 4));
        b.zombies.add(new Spot(3, 0, -5));
        b.zombies.add(new Spot(6, 0, 0));
        return b.done(null);
    }

    private static Design castle(Builder b) {
        int h = 18;
        b.floor(-h, -h, h, h);
        // Ringmauer mit Tor im Süden
        for (int i = -h; i <= h; i++) {
            if (Math.abs(i) > 2) {
                b.wall(i, h, 8, 5);
                b.wall(i, h - 1, 8, 6);
            }
            b.wall(i, -h, 8, 5);
            b.wall(i, -h + 1, 8, 6);
            b.wall(-h, i, 8, 5);
            b.wall(-h + 1, i, 8, 6);
            b.wall(h, i, 8, 5);
            b.wall(h - 1, i, 8, 6);
        }
        b.roundTower(-h, -h, 4, 15, 6, 1, 0);
        b.roundTower(h, -h, 4, 15, 9, -1, 0);
        b.roundTower(-h, h, 4, 15, 8, 1, 0);
        b.roundTower(h, h, 4, 15, 5, -1, 0);
        // Torhaus
        b.roundTower(-5, h, 2, 11, 4, 0, -1);
        b.roundTower(5, h, 2, 11, 3, 0, -1);
        for (int x = -2; x <= 2; x++) {
            for (int y = 4; y < 7; y++) {
                if (y < 6 || b.damage(x, h, 2) == 0) {
                    b.put(x, y, h, y == 4 ? Mat.IRON_BARS : Mat.WALL);
                }
            }
        }
        // Bergfried im Norden: 15 x 11 Blöcke, zwei Stockwerke
        for (int x = -7; x <= 7; x++) {
            for (int z = -13; z <= -3; z++) {
                boolean edge = Math.abs(x) == 7 || z == -13 || z == -3;
                if (edge) {
                    b.wall(x, z, 14, 6);
                } else {
                    b.put(x, -1, z, Mat.FLOOR);
                    for (int y = 0; y < 14; y++) {
                        b.put(x, y, z, Mat.AIR);
                    }
                    if (b.damage(x, z, 4) < 3) {
                        b.put(x, 6, z, Mat.PLANKS);
                    }
                }
            }
        }
        for (int y = 0; y < 4; y++) {
            for (int x = -1; x <= 1; x++) {
                b.put(x, y, -3, Mat.AIR);
            }
        }
        for (int y = 0; y <= 6; y++) {
            b.put(6, y, -5, Mat.LADDER, 3);
            b.put(7, y, -5, Mat.WALL);
        }
        for (int x = -6; x <= -3; x++) {
            b.put(x, 0, -12, Mat.BOOKSHELF);
            b.put(x, 1, -12, Mat.BOOKSHELF);
        }
        b.put(0, 0, -12, Mat.CHEST_CASTLE, 2);
        b.put(-5, 7, -5, Mat.CHEST_CASTLE, 1);
        b.put(-5, 6, -5, Mat.PLANKS);
        b.put(2, 0, -12, Mat.LANTERN);
        b.put(-2, 0, -12, Mat.LANTERN);
        b.put(-6, 0, -4, Mat.SPAWNER);
        b.put(14, 0, 8, Mat.SPAWNER);
        b.put(-14, 0, -2, Mat.CHEST_RUIN, 1);
        for (int i = 0; i < 24; i++) {
            b.put(b.r.nextInt(13) - 6, b.r.nextInt(5), b.r.nextBoolean() ? -12 : -4, Mat.COBWEB);
        }
        b.rubble(-15, -1, 15, 15, 70);
        b.zombies.add(new Spot(-8, 0, 6));
        b.zombies.add(new Spot(8, 0, 6));
        b.zombies.add(new Spot(0, 0, 10));
        b.zombies.add(new Spot(-12, 0, -8));
        b.zombies.add(new Spot(12, 0, -8));
        b.zombies.add(new Spot(2, 0, -7));
        return b.done(vault(b));
    }

    /** Verlies unter der Burg: 19 x 17 Blöcke, Boden 9 Blöcke unter dem Burghof, Treppe vom Bergfried. */
    private static Spot vault(Builder b) {
        int floor = -10;
        for (int x = -9; x <= 9; x++) {
            for (int z = -10; z <= 6; z++) {
                boolean edge = Math.abs(x) == 9 || z == -10 || z == 6;
                for (int y = floor; y <= floor + 6; y++) {
                    if (y == floor) {
                        b.put(x, y, z, b.r.nextInt(5) == 0 ? Mat.SCULK : Mat.DEEP_FLOOR);
                    } else if (edge || y == floor + 6) {
                        b.put(x, y, z, Mat.DEEP_WALL);
                    } else {
                        b.put(x, y, z, Mat.AIR);
                    }
                }
            }
        }
        for (int x : new int[]{-5, 5}) {
            for (int z : new int[]{-6, 0}) {
                for (int y = floor + 1; y < floor + 6; y++) {
                    b.put(x, y, z, Mat.DEEP_WALL);
                }
                b.put(x, floor + 3, z + 1, Mat.SOUL_LANTERN);
                b.put(x, floor + 2, z + 1, Mat.DEEP_WALL);
            }
        }
        b.put(-2, floor + 1, -9, Mat.CHEST_TREASURE, 2);
        b.put(2, floor + 1, -9, Mat.CHEST_TREASURE, 2);
        b.put(0, floor + 1, -9, Mat.SOUL_LANTERN);
        // Treppenschacht: an der Ostwand des Bergfrieds eine Leiter vom Hof bis ins Verlies
        for (int y = floor + 1; y <= -1; y++) {
            b.put(-5, y, -8, Mat.LADDER, 1);
            b.put(-6, y, -8, Mat.DEEP_WALL);
        }
        return new Spot(0, floor + 1, -2);
    }
}
