package dev.mathcraft.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Bauplan der Stadtmauer: ein quadratischer Ring um die Dorfmitte, 3 Blöcke dick, mit einem Tor in jeder
 * Seite, einem Turm in jeder Ecke, Treppen zum Wehrgang und festen Posten für Wächter.
 * Reine Mathematik, kennt kein Minecraft. Alle Höhen zählen ab dem Boden: Index 0 ist der erste freie Block
 * über dem Gelände.
 *
 * <p>Richtungen: 0 = Norden (-z), 1 = Osten (+x), 2 = Süden (+z), 3 = Westen (-x).
 */
public final class WallPlan {
    private WallPlan() {
    }

    /** Dicke der Mauer in Blöcken. */
    public static final int THICKNESS = 3;
    /** Kleinster und größter Mauerradius (Schachbrettmaß von der Dorfmitte bis zur Außenkante). */
    public static final int MIN_RADIUS = 26;
    public static final int MAX_RADIUS = 56;
    /** Das Tor ist 2 * GATE_HALF + 1 = 5 Blöcke breit und GATE_HEIGHT hoch. */
    public static final int GATE_HALF = 2;
    public static final int GATE_HEIGHT = 4;
    /** Höhe der Außenmauer, des Wehrgangs und der Ecktürme. */
    public static final int OUTER_HEIGHT = 6;
    public static final int WALK_HEIGHT = 5;
    public static final int TOWER_HEIGHT = 10;
    /** Ein Eckturm ist {@code TOWER_SIZE} x {@code TOWER_SIZE} Blöcke groß und ragt nach innen über die Mauer hinaus. */
    public static final int TOWER_SIZE = 7;
    /** Seitlicher Abstand der Treppen vom Tor. */
    public static final int RAMP_OFFSET = 6;

    /** Wofür ein Mauerblock da ist (bestimmt das Material). */
    public enum Part { OUTER, MIDDLE, INNER, PILLAR, TOWER }

    /**
     * Eine Säule der Mauer. Die Blöcke mit Index {@code openHeight} bis {@code height - 1} sind massiv,
     * darunter ist frei (Tordurchgang). {@code merlon}: ein zusätzlicher Zinnenblock auf Index {@code height}.
     */
    public record Column(int dx, int dz, int openHeight, int height, Part part, boolean merlon) {
    }

    /** Eine Stufe der Treppe zum Wehrgang: Stufenblock auf Index {@code stairIndex}, darunter Vollblöcke. */
    public record Ramp(int dx, int dz, int stairIndex, int facing) {
    }

    /** Ein Posten für einen Wächter. {@code top}: oben auf einem Turm statt am Boden. */
    public record Post(int dx, int dz, boolean top, String name) {
    }

    public enum DecoKind {
        BANNER, TORCH, BARS, LANTERN, CORBEL, BUTTRESS, BUTTRESS_CAP,
        STRAW, BARREL, ROOM_TORCH, BED_FOOT, BED_HEAD
    }

    /** Abstand der Turmmitte von der Außenkante. */
    public static final int TOWER_CENTRE = TOWER_SIZE / 2;

    /** Höhe des Wohnraums im Turm und seines Eingangs. */
    public static final int ROOM_HEIGHT = 3;
    public static final int DOOR_HEIGHT = 2;

    /** Schmuck an der Mauer und Einrichtung der Türme. Er sitzt auf dem Boden der Mauersäule ({@code supportDx}, {@code supportDz}). */
    public record Deco(int dx, int dz, int supportDx, int supportDz, int index, int facing, DecoKind kind) {
    }

    /** Schmuck außen an der Mauer und die Einrichtung der Turmzimmer. */
    public static List<Deco> decorations(int r) {
        List<Deco> out = new ArrayList<>();
        int towerEdge = r - (TOWER_SIZE - 1);
        for (int side = 0; side < 4; side++) {
            for (int lateral = -GATE_HALF; lateral <= GATE_HALF; lateral++) {
                add(out, r, side, lateral, r, GATE_HEIGHT - 1, DecoKind.BARS);
            }
            add(out, r, side, 0, r + 1, OUTER_HEIGHT - 1, DecoKind.BANNER);
            for (int sign = -1; sign <= 1; sign += 2) {
                add(out, r, side, sign * (GATE_HALF + 2), r + 1, 2, DecoKind.TORCH);
                add(out, r, side, sign * (r - TOWER_CENTRE), r + 1, TOWER_HEIGHT - 3, DecoKind.BANNER);
                add(out, r, side, sign * (GATE_HALF + 1), r, OUTER_HEIGHT + 2, DecoKind.LANTERN);
                // Strebepfeiler alle 8 Blöcke, dazwischen ein weiteres Banner und ein Gesims unter der Brüstung
                for (int at = GATE_HALF + 8; at < towerEdge; at += 8) {
                    for (int h = -2; h <= 2; h++) {
                        add(out, r, side, sign * at, r + 1, h, DecoKind.BUTTRESS);
                    }
                    add(out, r, side, sign * at, r + 1, 3, DecoKind.BUTTRESS_CAP);
                    if (at + 4 < towerEdge) {
                        add(out, r, side, sign * (at + 4), r + 1, 3, DecoKind.BANNER);
                    }
                }
                for (int at = GATE_HALF + 3; at < towerEdge; at += 2) {
                    add(out, r, side, sign * at, r + 1, OUTER_HEIGHT - 1, DecoKind.CORBEL);
                }
            }
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                furnishTower(out, r, sx, sz);
            }
        }
        return out;
    }

    /** Ein Turmzimmer: drei Betten für Dorfbewohner, zwei Strohlager für Wächter, Fass und Fackel. */
    private static void furnishTower(List<Deco> out, int r, int sx, int sz) {
        int outward = sx > 0 ? 1 : 3;
        int inward = sx > 0 ? 3 : 1;
        furnish(out, r, sx, sz, r - 2, r - 1, outward, DecoKind.BED_FOOT);
        furnish(out, r, sx, sz, r - 1, r - 1, outward, DecoKind.BED_HEAD);
        furnish(out, r, sx, sz, r - 2, r - 3, outward, DecoKind.BED_FOOT);
        furnish(out, r, sx, sz, r - 1, r - 3, outward, DecoKind.BED_HEAD);
        furnish(out, r, sx, sz, r - 4, r - 1, inward, DecoKind.BED_FOOT);
        furnish(out, r, sx, sz, r - 5, r - 1, inward, DecoKind.BED_HEAD);
        furnish(out, r, sx, sz, r - 1, r - 5, 0, DecoKind.STRAW);
        furnish(out, r, sx, sz, r - 2, r - 5, 0, DecoKind.STRAW);
        furnish(out, r, sx, sz, r - 5, r - 2, 0, DecoKind.BARREL);
        furnish(out, r, sx, sz, r - 1, r - 4, 0, DecoKind.ROOM_TORCH);
    }

    /** Möbel stehen alle auf dem Boden der Turmmitte, damit das Zimmer eben ist. */
    private static void furnish(List<Deco> out, int r, int sx, int sz, int ax, int az, int facing, DecoKind kind) {
        int c = r - TOWER_CENTRE;
        out.add(new Deco(sx * ax, sz * az, sx * c, sz * c, 0, facing, kind));
    }

    /** Wie viel unten in dieser Turmsäule frei bleibt: Wohnraum (5 x 5), zwei Eingänge zur Dorfseite, sonst nichts. */
    private static int towerOpening(int ax, int az, int r) {
        if (ax >= r - 5 && ax <= r - 1 && az >= r - 5 && az <= r - 1) {
            return ROOM_HEIGHT;
        }
        return (ax == r - 6 && az == r - 4) || (az == r - 6 && ax == r - 4) ? DOOR_HEIGHT : 0;
    }

    private static void add(List<Deco> out, int r, int side, int lateral, int dist, int index, DecoKind kind) {
        int dx = side == 0 || side == 2 ? lateral : (side == 1 ? dist : -dist);
        int dz = side == 1 || side == 3 ? lateral : (side == 2 ? dist : -dist);
        int sx = Math.max(-r, Math.min(r, dx));
        int sz = Math.max(-r, Math.min(r, dz));
        out.add(new Deco(dx, dz, sx, sz, index, side, kind));
    }

    /** Welcher Radius passt zu einem Dorf, dessen entferntestes Bett {@code farthestBed} von der Mitte liegt. */
    public static int radiusFor(int farthestBed) {
        return Math.max(MIN_RADIUS, Math.min(MAX_RADIUS, farthestBed + 12));
    }

    public static List<Column> columns(int r) {
        List<Column> out = new ArrayList<>();
        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                int d = Math.max(Math.abs(dx), Math.abs(dz));
                int towerEdge = r - (TOWER_SIZE - 1);
                if (Math.abs(dx) >= towerEdge && Math.abs(dz) >= towerEdge) {
                    boolean edge = Math.abs(dx) == r || Math.abs(dx) == towerEdge
                            || Math.abs(dz) == r || Math.abs(dz) == towerEdge;
                    out.add(new Column(dx, dz, towerOpening(Math.abs(dx), Math.abs(dz), r), TOWER_HEIGHT, Part.TOWER, edge && ((dx + dz) & 1) == 0));
                    continue;
                }
                if (d < r - (THICKNESS - 1)) {
                    continue;
                }
                boolean northSouth = Math.abs(dz) >= Math.abs(dx);
                int lateral = Math.abs(northSouth ? dx : dz);
                int ring = d == r ? 0 : (d == r - 1 ? 1 : 2);
                int base = ring == 0 ? OUTER_HEIGHT : WALK_HEIGHT;
                Part part = ring == 0 ? Part.OUTER : (ring == 1 ? Part.MIDDLE : Part.INNER);
                if (lateral <= GATE_HALF) {
                    out.add(new Column(dx, dz, GATE_HEIGHT, base, part, false));
                } else if (lateral == GATE_HALF + 1) {
                    out.add(new Column(dx, dz, 0, base + 2, Part.PILLAR, false));
                } else {
                    out.add(new Column(dx, dz, 0, base, part, ring == 0 && ((dx + dz) & 1) == 0));
                }
            }
        }
        return out;
    }

    /** Treppen zum Wehrgang: je Seite 5 Stufen, die zur Mauer hin ansteigen. */
    public static List<Ramp> ramps(int r) {
        List<Ramp> out = new ArrayList<>();
        int inner = r - (THICKNESS - 1);
        for (int k = 1; k <= WALK_HEIGHT; k++) {
            int dist = inner - k;
            int idx = WALK_HEIGHT - k;
            out.add(new Ramp(RAMP_OFFSET, -dist, idx, 0));
            out.add(new Ramp(dist, RAMP_OFFSET, idx, 1));
            out.add(new Ramp(RAMP_OFFSET, dist, idx, 2));
            out.add(new Ramp(-dist, RAMP_OFFSET, idx, 3));
        }
        return out;
    }

    private static final int[] LATERAL = {0, -2, 2, -1, 1};
    private static final int[][] TOP_SPOTS = {
            {0, 0}, {1, 0}, {0, 1}, {-1, 0}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};

    /** Posten des i-ten Ritters: reihum hinter den vier Toren, ab dem sechsten je Tor eine Reihe weiter innen. */
    public static Post knightPost(int r, int i) {
        int k = i / 4;
        return atGate(r, i % 4, LATERAL[k % LATERAL.length], r - THICKNESS - 2 - 2 * (k / LATERAL.length), "Torwache");
    }

    /** Posten des i-ten Hauptmanns: neben einem Tor, beginnend im Süden. */
    public static Post captainPost(int r, int i) {
        return atGate(r, (i + 2) % 4, 4 + i / 4, r - THICKNESS - 2, "Hauptmann");
    }

    /** Posten des i-ten Bogenschützen: reihum auf den vier Turmdächern (Nordwest, Nordost, Südost, Südwest). */
    public static Post archerPost(int r, int i) {
        int tower = i % 4;
        int[] spot = TOP_SPOTS[(i / 4) % TOP_SPOTS.length];
        int c = r - TOWER_CENTRE;
        return new Post((tower == 1 || tower == 2 ? c : -c) + spot[0], (tower >= 2 ? c : -c) + spot[1], true, "Turmwache");
    }

    private static Post atGate(int r, int side, int lateral, int dist, String name) {
        int dx = side == 0 || side == 2 ? lateral : (side == 1 ? dist : -dist);
        int dz = side == 1 || side == 3 ? lateral : (side == 2 ? dist : -dist);
        return new Post(dx, dz, false, name);
    }
}
