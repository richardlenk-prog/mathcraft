package dev.mathcraft.village;

import dev.mathcraft.Mathcraft;
import dev.mathcraft.config.MathcraftConfig;
import dev.mathcraft.entity.GuardEntity;
import dev.mathcraft.entity.ModEntities;
import dev.mathcraft.model.VillageRegistry;
import dev.mathcraft.model.WarRules;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Krieg zwischen Städten, die nah beieinander liegen. Der Angreifer schickt bis zu drei Wellen vor das Tor der
 * anderen Stadt. Gekämpft wird nur zwischen Wächtern; Dorfbewohner und Gebäude bleiben unversehrt.
 * Ein Krieg wird nicht gespeichert: Beim Verlassen der Welt herrscht wieder Frieden.
 */
public final class WarService {
    private WarService() {
    }

    private static final int BATTLE_DISTANCE = 96;

    private static final class War {
        final int attacker;
        final int defender;
        int wave;
        int attackerWins;
        int defenderWins;
        boolean waveRunning;
        long nextWave;
        long waveStarted;

        War(int attacker, int defender) {
            this.attacker = attacker;
            this.defender = defender;
        }
    }

    private static War war;
    private static long peaceUntil;

    public static void reset() {
        war = null;
        peaceUntil = 0;
    }

    /** Läuft gerade ein Angriff dieser Stadt auf jene? Sonst ziehen sich Angreifer zurück. */
    public static boolean isActive(int attacker, int defender) {
        return war != null && war.attacker == attacker && war.defender == defender;
    }

    static boolean atWar(int villageId) {
        return war != null && (war.attacker == villageId || war.defender == villageId);
    }

    static void tick(ServerLevel level, List<ServerPlayer> players, long time, List<VillageRegistry.Village> villages,
                     MathcraftConfig cfg, RandomGenerator rng) {
        if (time % 100 != 90) {
            return;
        }
        if (war == null) {
            // Etwa alle paar Spieltage bricht zwischen Nachbarstädten ein Streit aus.
            if (cfg.warsEnabled && time >= peaceUntil && rng.nextInt(WarRules.DECLARE_ONE_IN) == 0) {
                for (VillageRegistry.Village v : villages) {
                    VillageRegistry.Village enemy = neighbour(villages, v, cfg.warDistance);
                    if (v.wallDone && enemy != null && near(players, enemy)) {
                        declare(level, v, enemy, time);
                        return;
                    }
                }
            }
            return;
        }
        VillageRegistry.Village attacker = byId(villages, war.attacker);
        VillageRegistry.Village defender = byId(villages, war.defender);
        if (attacker == null || defender == null || !near(players, defender)) {
            return;
        }
        AABB area = area(defender);
        List<GuardEntity> guards = level.getEntitiesOfClass(GuardEntity.class, area);
        List<GuardEntity> raiders = guards.stream().filter(g -> g.raidTarget() == war.defender).toList();
        List<GuardEntity> home = guards.stream()
                .filter(g -> g.raidTarget() == 0 && g.faction() == war.defender).toList();
        long defenders = home.size();

        if (!war.waveRunning) {
            if (time >= war.nextWave) {
                spawnWave(level, attacker, defender, time);
            }
            return;
        }
        WarRules.Result result = WarRules.wave(raiders.size(), (int) defenders, time - war.waveStarted);
        if (result == WarRules.Result.RUNNING) {
            // Wer keinen Gegner sieht, sucht sich den nächsten, sonst bleiben die Letzten einfach stehen.
            hunt(raiders, home);
            hunt(home, raiders);
            return;
        }
        war.waveRunning = false;
        war.nextWave = time + WarRules.PAUSE_TICKS;
        if (result == WarRules.Result.ATTACKER) {
            war.attackerWins++;
            say(level, "Die Angreifer haben die Welle " + war.wave + " gewonnen.");
        } else {
            war.defenderWins++;
            say(level, "Die Verteidiger haben die Welle " + war.wave + " abgewehrt.");
        }
        raiders.forEach(GuardEntity::discard);
        if (WarRules.decided(war.wave, war.attackerWins, war.defenderWins)) {
            boolean attackerWon = war.attackerWins > war.defenderWins;
            VillageRegistry.Village winner = attackerWon ? attacker : defender;
            VillageRegistry.Village loser = attackerWon ? defender : attacker;
            winner.prosperity += loser.prosperity / 2.0;
            loser.prosperity /= 2.0;
            say(level, "Friede: Die Stadt bei " + winner.x + ", " + winner.z + " hat den Krieg gegen die Stadt bei "
                    + loser.x + ", " + loser.z + " gewonnen.");
            war = null;
            peaceUntil = time + WarRules.PEACE_TICKS;
        }
    }

    private static void hunt(List<GuardEntity> hunters, List<GuardEntity> prey) {
        for (GuardEntity hunter : hunters) {
            if (hunter.getTarget() != null && hunter.getTarget().isAlive()) {
                continue;
            }
            prey.stream().filter(GuardEntity::isAlive)
                    .min(Comparator.comparingDouble(hunter::distanceToSqr))
                    .ifPresent(hunter::setTarget);
        }
    }

    private static void declare(ServerLevel level, VillageRegistry.Village attacker,
                                VillageRegistry.Village defender, long time) {
        war = new War(attacker.id, defender.id);
        war.nextWave = time + 200;
        say(level, "Krieg! Die Stadt bei " + attacker.x + ", " + attacker.z + " zieht gegen die Stadt bei "
                + defender.x + ", " + defender.z + ".");
    }

    /** Stellt eine Welle vor das Tor, das dem Angreifer zugewandt ist. */
    private static void spawnWave(ServerLevel level, VillageRegistry.Village attacker,
                                  VillageRegistry.Village defender, long time) {
        int dx = attacker.x - defender.x;
        int dz = attacker.z - defender.z;
        int sx = Math.abs(dx) >= Math.abs(dz) ? Integer.signum(dx) : 0;
        int sz = sx == 0 ? Integer.signum(dz) : 0;
        int out = defender.wallRadius + 10;
        List<EntityType<GuardEntity>> troop = new ArrayList<>();
        for (int i = 0; i < WarRules.KNIGHTS; i++) {
            troop.add(ModEntities.KNIGHT);
        }
        for (int i = 0; i < WarRules.ARCHERS; i++) {
            troop.add(ModEntities.ARCHER);
        }
        troop.add(ModEntities.CAPTAIN);
        int spawned = 0;
        for (int i = 0; i < troop.size(); i++) {
            int side = i - troop.size() / 2;
            int x = defender.x + sx * (out + i % 2 * 2) + sz * side;
            int z = defender.z + sz * (out + i % 2 * 2) + sx * side;
            if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
                continue;
            }
            GuardEntity raider = troop.get(i).create(level, EntitySpawnReason.MOB_SUMMONED);
            if (raider == null) {
                continue;
            }
            raider.setPos(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5);
            raider.setStyle(attacker.style);
            raider.joinRaid(attacker.id, defender.id);
            // Marschziel: durch das Tor auf den Dorfplatz
            raider.setPost(defender.x + sx * 4 + sz * (side % 3), defender.y, defender.z + sz * 4 + sx * (side % 3));
            raider.equip();
            raider.setCustomName(Component.literal("§cAngreifer"));
            raider.setCustomNameVisible(true);
            raider.setPersistenceRequired();
            level.addFreshEntity(raider);
            spawned++;
        }
        if (spawned == 0) {
            return;
        }
        war.wave++;
        war.waveRunning = true;
        war.waveStarted = time;
        say(level, "Welle " + war.wave + " steht vor den Toren der Stadt bei " + defender.x + ", " + defender.z + "!");
    }

    /** Beginnt sofort einen Krieg gegen die nächste Stadt (für den Befehl). */
    static String startNow(ServerLevel level, VillageRegistry.Village defender,
                           List<VillageRegistry.Village> villages, int distance) {
        if (war != null) {
            return "Es läuft schon ein Krieg. Beenden mit /mathcraft war stop.";
        }
        if (!defender.wallDone) {
            return "Diese Stadt hat noch keine fertige Mauer.";
        }
        VillageRegistry.Village attacker = neighbour(villages, defender, distance);
        if (attacker == null) {
            return "Keine zweite Stadt mit Mauer innerhalb von " + distance + " Blöcken bekannt.";
        }
        declare(level, attacker, defender, level.getGameTime());
        return "Die erste Welle kommt gleich. Bleib in der Nähe.";
    }

    public static String stop() {
        if (war == null) {
            return "Gerade ist Frieden.";
        }
        war = null;
        return "Der Krieg ist beendet. Die Angreifer ziehen ab.";
    }

    private static VillageRegistry.Village neighbour(List<VillageRegistry.Village> villages,
                                                     VillageRegistry.Village v, int distance) {
        VillageRegistry.Village best = null;
        double bestD = distance;
        for (VillageRegistry.Village other : villages) {
            double d = Math.hypot(other.x - v.x, other.z - v.z);
            if (other != v && other.wallDone && d <= bestD) {
                best = other;
                bestD = d;
            }
        }
        return best;
    }

    private static VillageRegistry.Village byId(List<VillageRegistry.Village> villages, int id) {
        for (VillageRegistry.Village v : villages) {
            if (v.id == id) {
                return v;
            }
        }
        return null;
    }

    private static AABB area(VillageRegistry.Village v) {
        int reach = v.wallRadius + 32;
        return new AABB(v.x - reach, v.y - 48, v.z - reach, v.x + reach, v.y + 48, v.z + reach);
    }

    private static boolean near(List<ServerPlayer> players, VillageRegistry.Village v) {
        for (ServerPlayer p : players) {
            if (Math.max(Math.abs(p.getBlockX() - v.x), Math.abs(p.getBlockZ() - v.z)) <= BATTLE_DISTANCE) {
                return true;
            }
        }
        return false;
    }

    private static void say(ServerLevel level, String text) {
        Mathcraft.LOGGER.info("Mathcraft: {}", text);
        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal(text), false);
    }
}
