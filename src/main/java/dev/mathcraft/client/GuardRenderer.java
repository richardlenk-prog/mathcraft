package dev.mathcraft.client;

import dev.mathcraft.entity.GuardEntity;
import dev.mathcraft.model.VillageRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.Identifier;

/** Menschen-Modell mit eigener Textur und der normalen Rüstungsschicht darüber. */
public class GuardRenderer extends HumanoidMobRenderer<GuardEntity, GuardRenderState, HumanoidModel<GuardRenderState>> {
    private final Identifier[] textures;

    public GuardRenderer(EntityRendererProvider.Context context, Identifier[] textures) {
        super(context, new HumanoidModel<>(modelWithNose()), 0.5f);
        this.textures = textures;
        addLayer(new HumanoidArmorLayer<>(this,
                ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel::new),
                context.getEquipmentRenderer()));
    }

    /** Spieler-Modell mit der Nase eines Dorfbewohners am Kopf (gleiche Maße: 2 x 4 x 2). */
    private static ModelPart modelWithNose() {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        mesh.getRoot().getChild("head").addOrReplaceChild("nose",
                CubeListBuilder.create().texOffs(24, 0).addBox(-1.0f, -3.0f, -6.0f, 2.0f, 4.0f, 2.0f),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    @Override
    public GuardRenderState createRenderState() {
        return new GuardRenderState();
    }

    @Override
    public void extractRenderState(GuardEntity guard, GuardRenderState state, float partialTick) {
        super.extractRenderState(guard, state, partialTick);
        state.style = guard.style();
    }

    @Override
    public Identifier getTextureLocation(GuardRenderState state) {
        return textures[VillageRegistry.clampStyle(state.style)];
    }
}
