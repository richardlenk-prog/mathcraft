package dev.mathcraft.model;

import java.util.ArrayList;
import java.util.List;

/** Merkt sich je Region, ob dort eine Ruine steht, und ob der Wächter im Verlies schon erschienen ist. */
public final class RuinRegistry {
    public static final class Entry {
        public final int rx;
        public final int rz;
        /** Art der Ruine (Ordnungszahl von {@link RuinPlan.Kind}), -1 = hier entsteht keine. */
        public final int kind;
        public final int x;
        public final int y;
        public final int z;
        public boolean wardenDone;

        Entry(int rx, int rz, int kind, int x, int y, int z, boolean wardenDone) {
            this.rx = rx;
            this.rz = rz;
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.z = z;
            this.wardenDone = wardenDone;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public List<Entry> all() {
        return entries;
    }

    public boolean done(int rx, int rz) {
        for (Entry e : entries) {
            if (e.rx == rx && e.rz == rz) {
                return true;
            }
        }
        return false;
    }

    public void add(int rx, int rz, int kind, int x, int y, int z) {
        entries.add(new Entry(rx, rz, kind, x, y, z, false));
    }

    public Entry nearest(int x, int z) {
        Entry best = null;
        long bestD = Long.MAX_VALUE;
        for (Entry e : entries) {
            long dx = e.x - x;
            long dz = e.z - z;
            if (e.kind >= 0 && dx * dx + dz * dz < bestD) {
                bestD = dx * dx + dz * dz;
                best = e;
            }
        }
        return best;
    }

    public String toText() {
        StringBuilder sb = new StringBuilder("# Mathcraft Ruinen\n");
        for (Entry e : entries) {
            sb.append(e.rx).append(';').append(e.rz).append(';').append(e.kind).append(';').append(e.x).append(';')
                    .append(e.y).append(';').append(e.z).append(';').append(e.wardenDone ? 1 : 0).append('\n');
        }
        return sb.toString();
    }

    public static RuinRegistry fromText(String text) {
        RuinRegistry reg = new RuinRegistry();
        for (String line : text.split("\\R")) {
            String[] f = line.trim().split(";");
            if (f.length < 7) {
                continue;
            }
            try {
                reg.entries.add(new Entry(Integer.parseInt(f[0]), Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                        Integer.parseInt(f[3]), Integer.parseInt(f[4]), Integer.parseInt(f[5]), f[6].equals("1")));
            } catch (NumberFormatException ignored) {
                // kaputte Zeile überspringen
            }
        }
        return reg;
    }
}
