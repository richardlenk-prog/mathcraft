package dev.mathcraft.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** Merkt sich je Region, ob dort schon ein Weiler steht oder keiner hinpasst. Speichert sich als Text. */
public final class HamletRegistry {
    /** {@code built} false: In dieser Region gibt es keinen geeigneten Platz. */
    public record Entry(int rx, int rz, boolean built, int x, int z) {
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public Entry get(int rx, int rz) {
        return entries.get(rx + "," + rz);
    }

    public void built(int rx, int rz, int x, int z) {
        entries.put(rx + "," + rz, new Entry(rx, rz, true, x, z));
    }

    public void none(int rx, int rz) {
        entries.put(rx + "," + rz, new Entry(rx, rz, false, 0, 0));
    }

    /** Der nächste gebaute Weiler oder null. */
    public Entry nearest(int x, int z) {
        Entry best = null;
        double bestD = Double.MAX_VALUE;
        for (Entry e : entries.values()) {
            double d = Math.hypot(e.x() - x, e.z() - z);
            if (e.built() && d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    public String toText() {
        StringBuilder sb = new StringBuilder("mathcraft-hamlets 1\n");
        for (Entry e : entries.values()) {
            sb.append(e.rx()).append(';').append(e.rz()).append(';').append(e.built() ? 1 : 0).append(';')
                    .append(e.x()).append(';').append(e.z()).append('\n');
        }
        return sb.toString();
    }

    /** Kaputte Zeilen werden übersprungen. */
    public static HamletRegistry fromText(String text) {
        HamletRegistry r = new HamletRegistry();
        for (String line : text.split("\\R")) {
            String[] f = line.trim().split(";");
            if (f.length < 5) {
                continue;
            }
            try {
                int rx = Integer.parseInt(f[0]);
                int rz = Integer.parseInt(f[1]);
                r.entries.put(rx + "," + rz, new Entry(rx, rz, f[2].equals("1"),
                        Integer.parseInt(f[3]), Integer.parseInt(f[4])));
            } catch (NumberFormatException ignored) {
                // Zeile überspringen
            }
        }
        return r;
    }
}
