package com.eternity.simulation.client;

import com.eternity.simulation.client.model.MinesBlacksmithModel;
import com.eternity.simulation.entity.MinesBlacksmithEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Renderer for the unique blacksmith of the Mines. */
public class MinesBlacksmithRenderer
        extends GeoEntityRenderer<MinesBlacksmithEntity> {

    public MinesBlacksmithRenderer(EntityRendererProvider.Context context) {
        super(context, new MinesBlacksmithModel());
        this.shadowRadius = 0.65f;
        // Кристаллы (лампа, наруч, линзы окуляров, значок, резонатор молота)
        // светятся в темноте Шахт. Маска — mines_blacksmith_glowmask.png рядом
        // с основной текстурой; GeckoLib требует совпадения размеров 1:1.
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
