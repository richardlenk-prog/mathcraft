package dev.mathcraft.model;

/**
 * Jahreszeiten-Uhr. Reine Mathematik, kennt kein Minecraft.
 * Ein Minecraft-Tag hat 24000 Ticks; eine Jahreszeit dauert {@code daysPerSeason} Tage.
 */
public enum Season {
    SPRING("Frühling"),
    SUMMER("Sommer"),
    AUTUMN("Herbst"),
    WINTER("Winter");

    public static final long TICKS_PER_DAY = 24_000L;

    private final String germanName;

    Season(String germanName) {
        this.germanName = germanName;
    }

    public String germanName() {
        return germanName;
    }

    /** Wo im Jahr wir gerade sind. */
    public record Position(Season season, int dayInSeason, int daysPerSeason, long year) {
    }

    public static Position at(long gameTime, int daysPerSeason) {
        int len = Math.max(1, daysPerSeason);
        long day = Math.max(0L, gameTime) / TICKS_PER_DAY;
        int seasonIndex = (int) ((day / len) % 4);
        int dayInSeason = (int) (day % len) + 1;
        long year = day / (len * 4L) + 1;
        return new Position(values()[seasonIndex], dayInSeason, len, year);
    }
}
