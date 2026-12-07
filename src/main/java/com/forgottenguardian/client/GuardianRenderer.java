package com.forgottenguardian.client;

import com.forgottenguardian.GuardianMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class GuardianRenderer<T extends Entity & GeoAnimatable> extends GeoEntityRenderer<T> {
    public GuardianRenderer(EntityRendererProvider.Context ctx, String id, float scale, boolean glow) {
        super(ctx, new Model<>(id));
        this.scaleWidth = scale;
        this.scaleHeight = scale;
        this.shadowRadius = 0.6f * scale;
        if (glow) addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override protected float getDeathMaxRotation(T entity) { return 0f; }

    static class Model<T extends GeoAnimatable> extends GeoModel<T> {
        private final String id;
        Model(String id) { this.id = id; }
        @Override public ResourceLocation getModelResource(T a) { return GuardianMod.id("geo/entity/" + id + ".geo.json"); }
        @Override public ResourceLocation getTextureResource(T a) { return GuardianMod.id("textures/entity/" + id + ".png"); }
        @Override public ResourceLocation getAnimationResource(T a) { return GuardianMod.id("animations/entity/" + id + ".animation.json"); }

        @Override public void setCustomAnimations(T animatable, long instanceId, AnimationState<T> st) {
            super.setCustomAnimations(animatable, instanceId, st);
            if (!id.equals("true_guardian") || !(animatable instanceof Entity e)) return;
            float time = e.tickCount + st.getPartialTick();
            CoreGeoBone c1 = getAnimationProcessor().getBone("circle");
            CoreGeoBone c2 = getAnimationProcessor().getBone("circle2");
            CoreGeoBone g = getAnimationProcessor().getBone("ground_circle");
            if (c1 != null) c1.setRotZ(time * 0.018f);
            if (c2 != null) c2.setRotZ(-time * 0.028f);
            if (g != null) g.setRotY(time * 0.02f);
            for (int i = 0; i < 8; i++) {
                CoreGeoBone cl = getAnimationProcessor().getBone("cloud_" + i);
                if (cl == null) continue;
                cl.setPosX((float) Math.sin(time * 0.02 + i * 1.3) * 7f);
                cl.setPosY((float) Math.sin(time * 0.013 + i) * 3f);
                cl.setPosZ((float) Math.cos(time * 0.017 + i * 0.7) * 4f);
            }
        }
    }
}
