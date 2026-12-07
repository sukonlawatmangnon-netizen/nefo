package com.forgottenguardian;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, GuardianMod.MODID);
    private static RegistryObject<SimpleParticleType> reg(String n) { return PARTICLES.register(n, () -> new SimpleParticleType(true)); }
    public static final RegistryObject<SimpleParticleType> GLOW_GOLD = reg("glow_gold");
    public static final RegistryObject<SimpleParticleType> GLOW_RED = reg("glow_red");
    public static final RegistryObject<SimpleParticleType> GLOW_CYAN = reg("glow_cyan");
    public static final RegistryObject<SimpleParticleType> GLOW_VIOLET = reg("glow_violet");
    public static final RegistryObject<SimpleParticleType> GLOW_GREEN = reg("glow_green");
    public static final RegistryObject<SimpleParticleType> GLOW_WHITE = reg("glow_white");
    public static final RegistryObject<SimpleParticleType> SPARK_GOLD = reg("spark_gold");
    public static final RegistryObject<SimpleParticleType> SPARK_CYAN = reg("spark_cyan");
    public static final RegistryObject<SimpleParticleType> SPARK_RED = reg("spark_red");
    public static final RegistryObject<SimpleParticleType> PETAL = reg("petal");
}
