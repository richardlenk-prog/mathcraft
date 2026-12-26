package dev.mathcraft.entity;

import dev.mathcraft.Mathcraft;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Die drei Wächter-Figuren. */
public final class ModEntities {
    private ModEntities() {
    }

    public static final EntityType<GuardEntity> KNIGHT = register("guard_knight", 30.0, 0.30, 4.0);
    public static final EntityType<GuardEntity> ARCHER = register("guard_archer", 24.0, 0.30, 2.0);
    public static final EntityType<GuardEntity> CAPTAIN = register("guard_captain", 44.0, 0.31, 6.0);

    private static EntityType<GuardEntity> register(String name, double health, double speed, double damage) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE,
                Identifier.fromNamespaceAndPath(Mathcraft.MOD_ID, name));
        EntityType<GuardEntity> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.<GuardEntity>of(GuardEntity::new, MobCategory.MISC)
                        .sized(0.6f, 1.95f)
                        .build(key));
        FabricDefaultAttributeRegistry.register(type, GuardEntity.attributes(health, speed, damage));
        return type;
    }

    /** Sorgt dafür, dass die statischen Felder beim Start geladen werden. */
    public static void initialize() {
    }
}
