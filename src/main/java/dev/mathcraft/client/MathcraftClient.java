package dev.mathcraft.client;

import dev.mathcraft.Mathcraft;
import dev.mathcraft.entity.GuardEntity;
import dev.mathcraft.entity.ModEntities;
import dev.mathcraft.model.VillageRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

/** Meldet im Spiel-Client an, wie die Wächter gezeichnet werden. */
public class MathcraftClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        guard(ModEntities.KNIGHT, "guard_knight");
        guard(ModEntities.ARCHER, "guard_archer");
        guard(ModEntities.CAPTAIN, "guard_captain");
    }

    private static void guard(EntityType<GuardEntity> type, String name) {
        Identifier[] textures = new Identifier[5];
        for (int style = 0; style < textures.length; style++) {
            textures[style] = Identifier.fromNamespaceAndPath(Mathcraft.MOD_ID,
                    "textures/entity/" + name + "_" + VillageRegistry.styleKey(style) + ".png");
        }
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, type,
                context -> new GuardRenderer(context, textures));
    }
}
