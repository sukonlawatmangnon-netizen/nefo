package com.forgottenguardian.client;

import com.forgottenguardian.GuardianMod;
import com.forgottenguardian.ModEntities;
import com.forgottenguardian.ModItems;
import com.forgottenguardian.ModParticles;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = GuardianMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    public static final KeyMapping[] KEYS = new KeyMapping[13];
    private static final int[] CODES = {GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_B, GLFW.GLFW_KEY_N,
            GLFW.GLFW_KEY_M, GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_H, GLFW.GLFW_KEY_J, GLFW.GLFW_KEY_K, GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_Y};
    static {
        for (int i = 0; i < 13; i++)
            KEYS[i] = new KeyMapping(i < 12 ? "key.forgotten_guardian.hand_" + (i + 1) : "key.forgotten_guardian.armor_blast", KeyConflictContext.IN_GAME,
                    InputConstants.Type.KEYSYM, CODES[i], "key.categories.forgotten_guardian");
    }

    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e) { for (KeyMapping k : KEYS) e.register(k); }

    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModEntities.GREAT_SHEEP.get(), c -> new GuardianRenderer<>(c, "great_sheep", 1.0f, false));
        e.registerEntityRenderer(ModEntities.WOOL_SPIRIT.get(), c -> new GuardianRenderer<>(c, "wool_spirit", 1.0f, true));
        e.registerEntityRenderer(ModEntities.FORGOTTEN_ONE.get(), c -> new GuardianRenderer<>(c, "forgotten_one", 0.9f, false));
        e.registerEntityRenderer(ModEntities.ANCIENT_GUARDIAN.get(), c -> new GuardianRenderer<>(c, "ancient_guardian", 2.2f, true));
        e.registerEntityRenderer(ModEntities.TRUE_GUARDIAN.get(), c -> new GuardianRenderer<>(c, "true_guardian", 2.2f, true));
    }

    @SubscribeEvent public static void particles(RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(ModParticles.GLOW_GOLD.get(), s -> new GlowParticle.Provider(s, 1f, 0.8f, 0.3f, 0.35f, 26, 0f, true, false));
        e.registerSpriteSet(ModParticles.GLOW_RED.get(), s -> new GlowParticle.Provider(s, 1f, 0.15f, 0.25f, 0.4f, 24, 0f, true, false));
        e.registerSpriteSet(ModParticles.GLOW_CYAN.get(), s -> new GlowParticle.Provider(s, 0.3f, 1f, 0.95f, 0.35f, 24, 0f, true, false));
        e.registerSpriteSet(ModParticles.GLOW_VIOLET.get(), s -> new GlowParticle.Provider(s, 0.7f, 0.3f, 1f, 0.38f, 26, 0f, true, false));
        e.registerSpriteSet(ModParticles.GLOW_GREEN.get(), s -> new GlowParticle.Provider(s, 0.4f, 1f, 0.45f, 0.35f, 28, -0.002f, true, false));
        e.registerSpriteSet(ModParticles.GLOW_WHITE.get(), s -> new GlowParticle.Provider(s, 1f, 1f, 1f, 0.45f, 20, 0f, true, false));
        e.registerSpriteSet(ModParticles.SPARK_GOLD.get(), s -> new GlowParticle.Provider(s, 1f, 0.85f, 0.4f, 0.28f, 22, 0.01f, true, false));
        e.registerSpriteSet(ModParticles.SPARK_CYAN.get(), s -> new GlowParticle.Provider(s, 0.5f, 1f, 1f, 0.26f, 20, 0.01f, true, false));
        e.registerSpriteSet(ModParticles.SPARK_RED.get(), s -> new GlowParticle.Provider(s, 1f, 0.3f, 0.3f, 0.26f, 20, 0.02f, true, false));
        e.registerSpriteSet(ModParticles.PETAL.get(), s -> new GlowParticle.Provider(s, 1f, 1f, 1f, 0.22f, 80, 0.012f, false, true));
    }

    @SubscribeEvent public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            ItemProperties.register(ModItems.CHOSEN_BOW.get(), new ResourceLocation("pull"), (st, lv, en, seed) ->
                    en == null || en.getUseItem() != st ? 0.0F : (st.getUseDuration() - en.getUseItemRemainingTicks()) / 6.0F);
            ItemProperties.register(ModItems.CHOSEN_BOW.get(), new ResourceLocation("pulling"), (st, lv, en, seed) ->
                    en != null && en.isUsingItem() && en.getUseItem() == st ? 1.0F : 0.0F);
        });
    }
}
