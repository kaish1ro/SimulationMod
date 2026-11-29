package com.eternity.simulation.client.model;

import com.eternity.simulation.SimulationMod;
import com.eternity.simulation.entity.MinesBlacksmithEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/** GeckoLib model resources for the unique blacksmith of the Mines. */
public class MinesBlacksmithModel extends GeoModel<MinesBlacksmithEntity> {

    private static final ResourceLocation MODEL = new ResourceLocation(
            SimulationMod.MODID, "geo/mines_blacksmith.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            SimulationMod.MODID, "textures/entity/mines_blacksmith.png");
    private static final ResourceLocation ANIMATIONS = new ResourceLocation(
            SimulationMod.MODID, "animations/mines_blacksmith.animation.json");

    @Override
    public ResourceLocation getModelResource(MinesBlacksmithEntity entity) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(MinesBlacksmithEntity entity) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(MinesBlacksmithEntity entity) {
        return ANIMATIONS;
    }

    @Override
    public void setCustomAnimations(MinesBlacksmithEntity entity, long instanceId,
                                    AnimationState<MinesBlacksmithEntity> animationState) {
        GeoBone head = getBone("head").orElse(null);
        EntityModelData modelData = animationState.getData(DataTickets.ENTITY_MODEL_DATA);

        if (head != null && modelData != null) {
            head.setRotY(modelData.netHeadYaw() * Mth.DEG_TO_RAD);
            head.setRotX(Mth.clamp(modelData.headPitch() * Mth.DEG_TO_RAD,
                    -0.65f, 0.65f) - 0.04f);
        }
    }
}
