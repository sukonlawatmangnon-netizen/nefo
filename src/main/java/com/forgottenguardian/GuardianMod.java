package com.forgottenguardian;

import com.forgottenguardian.entity.*;
import com.forgottenguardian.net.Net;
import com.forgottenguardian.util.Scheduler;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(GuardianMod.MODID)
public class GuardianMod {
    public static final String MODID = "forgotten_guardian";
    public static final ResourceKey<DamageType> POWER_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, id("guardian_power"));

    public static ResourceLocation id(String p) { return new ResourceLocation(MODID, p); }

    public GuardianMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModSounds.SOUNDS.register(bus);
        ModParticles.PARTICLES.register(bus);
        ModEntities.ENTITIES.register(bus);
        ModItems.ITEMS.register(bus);
        ModItems.TABS.register(bus);
        bus.addListener(ModEntities::attributes);
        bus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(Net::init));
        MinecraftForge.EVENT_BUS.register(new CommonEvents());
        MinecraftForge.EVENT_BUS.register(new Scheduler());
        MinecraftForge.EVENT_BUS.addListener(GuardianCommands::register);
    }
}
