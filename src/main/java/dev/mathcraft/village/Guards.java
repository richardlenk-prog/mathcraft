package dev.mathcraft.village;

import dev.mathcraft.entity.GuardEntity;
import dev.mathcraft.entity.ModEntities;
import dev.mathcraft.model.VillageGrowth;
import dev.mathcraft.model.VillageRegistry;
import dev.mathcraft.model.WallPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.function.IntFunction;

/**
 * Wächter für Städte mit Mauer: je 5 Bewohner ein Ritter und ein Bogenschütze, je 10 davon ein Hauptmann.
 * Sie greifen Monster an, bleiben dauerhaft und tragen den Namen ihres Postens.
 */
final class Guards {
    private Guards() {
    }

    /** Höchstens so viele neue Wächter pro Aufruf, damit nicht alle auf einmal erscheinen. */
    private static final int PER_CALL = 4;

    /** Füllt fehlende Wächter auf. Überzählige bleiben, wenn das Dorf schrumpft. Gibt die Zahl der neuen zurück. */
    static int ensure(ServerLevel level, VillageRegistry.Village v) {
        if (v.wallRadius <= 0 || !v.wallDone) {
            return 0;
        }
        int reach = v.wallRadius + 8;
        AABB area = new AABB(v.x - reach, v.y - 48, v.z - reach, v.x + reach, v.y + 48, v.z + reach);
        int villagers = level.getEntitiesOfClass(Villager.class, area).size();
        List<GuardEntity> guards = level.getEntitiesOfClass(GuardEntity.class, area).stream()
                .filter(g -> g.raidTarget() == 0).toList();
        // Auch schon vorhandene Wächter tragen die Kleidung ihres Dorfes.
        for (GuardEntity g : guards) {
            g.setStyle(v.style);
            g.setFaction(v.id);
        }
        int pairs = VillageGrowth.pairsWanted(villagers);
        int r = v.wallRadius;
        int spawned = fill(level, v, guards, ModEntities.CAPTAIN, VillageGrowth.captainsWanted(villagers),
                i -> WallPlan.captainPost(r, i), PER_CALL);
        spawned += fill(level, v, guards, ModEntities.KNIGHT, pairs, i -> WallPlan.knightPost(r, i), PER_CALL - spawned);
        spawned += fill(level, v, guards, ModEntities.ARCHER, pairs, i -> WallPlan.archerPost(r, i), PER_CALL - spawned);
        return spawned;
    }

    private static int fill(ServerLevel level, VillageRegistry.Village v, List<GuardEntity> guards,
                            EntityType<GuardEntity> type, int wanted, IntFunction<WallPlan.Post> postOf, int limit) {
        int missing = wanted;
        for (GuardEntity g : guards) {
            if (g.getType() == type) {
                missing--;
            }
        }
        int spawned = 0;
        for (int i = 0; i < wanted && missing > 0 && spawned < limit; i++) {
            WallPlan.Post post = postOf.apply(i);
            int x = v.x + post.dx();
            int z = v.z + post.dz();
            boolean taken = false;
            for (GuardEntity g : guards) {
                taken |= g.getType() == type && g.postX() == x && g.postZ() == z;
            }
            if (!taken && spawn(level, v, type, post.name(), x, z, i % 4)) {
                missing--;
                spawned++;
            }
        }
        return spawned;
    }

    private static boolean spawn(ServerLevel level, VillageRegistry.Village v, EntityType<GuardEntity> type,
                                 String name, int x, int z, int tower) {
        // Türme in der Reihenfolge der Turmposten: Nordwest, Nordost, Südost, Südwest.
        int c = v.wallRadius - WallPlan.TOWER_CENTRE;
        int homeX = v.x + (tower == 1 || tower == 2 ? c : -c);
        int homeZ = v.z + (tower >= 2 ? c : -c);
        if (!level.hasChunkAt(new BlockPos(homeX, 64, homeZ))) {
            return false;
        }
        if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
            return false;
        }
        GuardEntity guard = type.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (guard == null) {
            return false;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        guard.setPost(x, y, z);
        int room = roomFloor(level, homeX, homeZ);
        if (room != Integer.MIN_VALUE) {
            guard.setHome(homeX, room, homeZ);
            guard.setPos(homeX + 0.5, room, homeZ + 0.5);
        } else {
            // Alte, massive Türme haben kein Zimmer: dann gleich auf den Posten.
            guard.setPos(x + 0.5, y, z + 0.5);
        }
        guard.setStyle(v.style);
        guard.setFaction(v.id);
        guard.equip();
        guard.setCustomName(Component.literal(name));
        guard.setPersistenceRequired();
        level.addFreshEntity(guard);
        return true;
    }

    /** Boden des Turmzimmers, oder {@link Integer#MIN_VALUE}, wenn der Turm keinen Hohlraum hat. */
    private static int roomFloor(ServerLevel level, int x, int z) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        int y = top - 4;
        while (y > top - 16 && !level.getBlockState(new BlockPos(x, y, z)).isAir()) {
            y--;
        }
        if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) {
            return Integer.MIN_VALUE;
        }
        while (y > top - 24 && level.getBlockState(new BlockPos(x, y - 1, z)).isAir()) {
            y--;
        }
        return y;
    }
}
