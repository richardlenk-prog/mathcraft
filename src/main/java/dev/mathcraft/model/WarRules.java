package dev.mathcraft.model;

/** Die Regeln des Städtekriegs ohne Minecraft, damit sie prüfbar sind. */
public final class WarRules {
    private WarRules() {
    }

    public static final int KNIGHTS = 4;
    public static final int ARCHERS = 3;
    /** Chance je Prüfung (alle 5 Sekunden): im Mittel etwa alle drei Spieltage. */
    public static final int DECLARE_ONE_IN = 700;
    public static final int WAVES = 3;
    public static final long PAUSE_TICKS = 600;
    /** Nach einem Krieg zwei Spieltage Ruhe. */
    public static final long PEACE_TICKS = 48000;
    /** Wer nach vier Minuten die Stadt nicht erobert hat, zieht ab. */
    public static final long WAVE_TICKS = 4800;

    public enum Result { RUNNING, ATTACKER, DEFENDER }

    public static Result wave(int raiders, int defenders, long age) {
        if (raiders == 0 || age > WAVE_TICKS) {
            return Result.DEFENDER;
        }
        return defenders == 0 ? Result.ATTACKER : Result.RUNNING;
    }

    /** Steht der Sieger fest? Zwei gewonnene Wellen reichen. */
    public static boolean decided(int wave, int attackerWins, int defenderWins) {
        return wave >= WAVES || attackerWins > WAVES / 2 || defenderWins > WAVES / 2;
    }
}
