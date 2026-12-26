package dev.mathcraft.model;

import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Wie sich die Oberfläche je nach Klimazone verändert. Reine Entscheidungsregeln, kennt kein Minecraft;
 * die Welt übersetzt ihre Blöcke in {@link Ground} und {@link Cover} und setzt das Ergebnis wieder um.
 *
 * <p>Trocken (Regenschatten): Pflanzen sterben zuerst, dann trocknet der Boden aus:
 * Gras, Erde, grobe Erde, Sand. Nahe an Wasser bleibt alles grün (Bewässerung).
 * <p>Feucht (Regenseite): grobe Erde wird Erde, Erde wird Gras, auf Gras wachsen Gras, Farn, Blumen und selten Setzlinge.
 * <p>Ein Schritt ändert immer nur Boden oder Bewuchs, nie beides gleichzeitig.
 */
public final class Landscape {
    private Landscape() {
    }

    public enum Ground { GRASS, DIRT, COARSE_DIRT, SAND, OTHER }

    public enum Cover { NONE, GRASS, FERN, FLOWER, DEAD_BUSH, SAPLING, OTHER }

    public record Change(Ground ground, Cover cover) {
    }

    private static boolean chance(double base, double speed, RandomGenerator rng) {
        return rng.nextDouble() < Math.min(1.0, base * Math.max(0.0, speed));
    }

    public static Optional<Change> next(Climate.Zone zone, Ground g, Cover c, boolean nearWater, double speed,
                                        boolean trees, RandomGenerator rng) {
        if (g == Ground.OTHER || c == Cover.OTHER || zone == Climate.Zone.NEUTRAL) {
            return Optional.empty();
        }

        if (zone == Climate.Zone.DRY) {
            if (nearWater) {
                return Optional.empty();
            }
            if (c == Cover.GRASS || c == Cover.FERN || c == Cover.FLOWER || c == Cover.SAPLING) {
                if (chance(0.5, speed, rng)) {
                    boolean bush = g != Ground.GRASS && rng.nextDouble() < 0.3;
                    return Optional.of(new Change(g, bush ? Cover.DEAD_BUSH : Cover.NONE));
                }
                return Optional.empty();
            }
            switch (g) {
                case GRASS:
                    return chance(0.25, speed, rng) ? Optional.of(new Change(Ground.DIRT, c)) : Optional.empty();
                case DIRT:
                    return chance(0.15, speed, rng) ? Optional.of(new Change(Ground.COARSE_DIRT, c)) : Optional.empty();
                case COARSE_DIRT:
                    return chance(0.08, speed, rng) ? Optional.of(new Change(Ground.SAND, c)) : Optional.empty();
                default:
                    return Optional.empty();
            }
        }

        // WET
        if (c == Cover.DEAD_BUSH) {
            return chance(0.5, speed, rng) ? Optional.of(new Change(g, Cover.NONE)) : Optional.empty();
        }
        switch (g) {
            case COARSE_DIRT:
                return chance(0.15, speed, rng) ? Optional.of(new Change(Ground.DIRT, c)) : Optional.empty();
            case DIRT:
                return chance(0.3, speed, rng) ? Optional.of(new Change(Ground.GRASS, c)) : Optional.empty();
            case GRASS:
                if (c == Cover.NONE && chance(0.4, speed, rng)) {
                    double r = rng.nextDouble();
                    Cover grown;
                    if (r < 0.03) {
                        grown = Cover.FLOWER;
                    } else if (r < 0.13) {
                        grown = Cover.FERN;
                    } else if (trees && r < 0.14) {
                        grown = Cover.SAPLING;
                    } else {
                        grown = Cover.GRASS;
                    }
                    return Optional.of(new Change(Ground.GRASS, grown));
                }
                return Optional.empty();
            default:
                return Optional.empty();
        }
    }
}
