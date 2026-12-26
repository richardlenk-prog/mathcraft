package dev.mathcraft.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Merkt sich die Dörfer, die der Mod verwaltet, und kann sie als Text speichern und wieder lesen.
 * Reine Java-Klasse, kennt kein Minecraft.
 */
public final class VillageRegistry {
    private static final String HEADER = "mathcraft-villages 1";

    /** Stile der Häuser. */
    public static final int STYLE_OAK = 0;
    public static final int STYLE_SPRUCE = 1;
    public static final int STYLE_DESERT = 2;
    public static final int STYLE_SAVANNA = 3;
    public static final int STYLE_SNOWY = 4;
    /** Kurzname je Stil, auch Teil der Texturnamen. */
    private static final String[] STYLE_KEYS = {"plains", "taiga", "desert", "savanna", "snowy"};
    private static final String[] STYLE_NAMES = {"Ebene", "Taiga", "Wüste", "Savanne", "Schnee"};

    public static int clampStyle(int style) {
        return Math.max(0, Math.min(STYLE_KEYS.length - 1, style));
    }

    public static String styleKey(int style) {
        return STYLE_KEYS[clampStyle(style)];
    }

    public static String styleName(int style) {
        return STYLE_NAMES[clampStyle(style)];
    }

    /** Ein Dorf. Die Mitte ist die Glocke. */
    public static final class Village {
        public final int id;
        public final int x;
        public final int y;
        public final int z;
        /** Wie viele Häuser der Mod hier schon gebaut hat. */
        public int houses;
        public double prosperity;
        /** Nummer des nächsten zu prüfenden Bauplatzes (siehe {@link VillageLayout#plots}). */
        public int nextPlot;
        /** 0 = noch keine Mauer geplant, sonst der Radius der geplanten oder fertigen Mauer. */
        public int wallRadius;
        public boolean wallDone;
        /** Letzter Spieltag, für den das Wachstum gerechnet wurde. */
        public long lastDay;
        public int style;
        /** Zuletzt gemeldete Größenstufe ({@link VillageGrowth.Tier#ordinal()}). */
        public int tier;

        Village(int id, int x, int y, int z) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private final List<Village> villages = new ArrayList<>();
    private int nextId = 1;

    public List<Village> all() {
        return Collections.unmodifiableList(villages);
    }

    public Village add(int x, int y, int z, long day, int style) {
        Village v = new Village(nextId++, x, y, z);
        v.lastDay = day;
        v.style = style;
        villages.add(v);
        return v;
    }

    /** Das nächste Dorf im Umkreis (Luftlinie), oder null. */
    public Village nearest(double x, double z, double maxDistance) {
        Village best = null;
        double bestD = maxDistance * maxDistance;
        for (Village v : villages) {
            double dx = v.x - x;
            double dz = v.z - z;
            double d = dx * dx + dz * dz;
            if (d <= bestD) {
                bestD = d;
                best = v;
            }
        }
        return best;
    }

    /** Gibt es schon ein Dorf, dessen Mitte höchstens {@code within} Blöcke (Schachbrettmaß) entfernt ist? */
    public boolean hasVillageWithin(int x, int z, int within) {
        for (Village v : villages) {
            if (Math.max(Math.abs(v.x - x), Math.abs(v.z - z)) <= within) {
                return true;
            }
        }
        return false;
    }

    public String toText() {
        StringBuilder sb = new StringBuilder(HEADER).append('\n');
        for (Village v : villages) {
            sb.append(v.id).append(';').append(v.x).append(';').append(v.y).append(';').append(v.z).append(';')
                    .append(v.houses).append(';').append(String.format(Locale.ROOT, "%.3f", v.prosperity)).append(';')
                    .append(v.nextPlot).append(';').append(v.wallRadius).append(';').append(v.wallDone ? 1 : 0).append(';')
                    .append(v.lastDay).append(';').append(v.style).append(';').append(v.tier).append('\n');
        }
        return sb.toString();
    }

    /** Liest einen gespeicherten Text. Kaputte Zeilen werden übersprungen. */
    public static VillageRegistry fromText(String text) {
        VillageRegistry reg = new VillageRegistry();
        if (text == null) {
            return reg;
        }
        for (String line : text.split("\\R")) {
            String s = line.trim();
            if (s.isEmpty() || s.startsWith("#") || s.equals(HEADER)) {
                continue;
            }
            String[] f = s.split(";");
            if (f.length < 12) {
                continue;
            }
            try {
                Village v = new Village(Integer.parseInt(f[0]), Integer.parseInt(f[1]),
                        Integer.parseInt(f[2]), Integer.parseInt(f[3]));
                v.houses = Math.max(0, Integer.parseInt(f[4]));
                double p = Double.parseDouble(f[5]);
                v.prosperity = Double.isFinite(p) ? Math.max(0.0, p) : 0.0;
                v.nextPlot = Math.max(0, Integer.parseInt(f[6]));
                v.wallRadius = Math.max(0, Integer.parseInt(f[7]));
                v.wallDone = f[8].trim().equals("1");
                v.lastDay = Long.parseLong(f[9]);
                v.style = clampStyle(Integer.parseInt(f[10]));
                v.tier = Math.max(0, Math.min(VillageGrowth.Tier.values().length - 1, Integer.parseInt(f[11])));
                reg.villages.add(v);
                reg.nextId = Math.max(reg.nextId, v.id + 1);
            } catch (NumberFormatException ignored) {
                // Zeile überspringen
            }
        }
        return reg;
    }
}
