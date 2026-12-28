package dev.mathcraft.client;

import dev.mathcraft.Mathcraft;
import dev.mathcraft.entity.GuardEntity;
import dev.mathcraft.entity.ModEntities;
import dev.mathcraft.model.VillageRegistry;
import dev.mathcraft.physics.RiverCurrent;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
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
        // Den eigenen Spieler (und sein Boot) bewegt das Spiel selbst, also schiebt die Strömung hier.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (Mathcraft.config.riverCurrent && client.player != null && !client.isPaused()
                    && !client.player.getAbilities().flying && !client.player.isSpectator()) {
                RiverCurrent.push(client.player.getVehicle() != null ? client.player.getVehicle() : client.player);
            }
        });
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
