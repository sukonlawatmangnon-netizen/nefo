package com.forgottenguardian.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.particles.SimpleParticleType;

public class GlowParticle extends TextureSheetParticle {
    static final ParticleRenderType ADD = new ParticleRenderType() {
        @Override public void begin(BufferBuilder b, TextureManager tm) {
            RenderSystem.depthMask(false);
            RenderSystem.setShader(GameRenderer::getParticleShader);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }
        @Override public void end(Tesselator t) { t.end(); RenderSystem.depthMask(true); RenderSystem.defaultBlendFunc(); }
        @Override public String toString() { return "FG_ADDITIVE"; }
    };
    private final boolean additive, spin;
    private final float startSize;

    GlowParticle(ClientLevel l, double x, double y, double z, double vx, double vy, double vz, SpriteSet s, float r, float g, float b, float size, int life, float grav, boolean additive, boolean spin) {
        super(l, x, y, z, vx, vy, vz);
        this.xd = vx; this.yd = vy; this.zd = vz;
        pickSprite(s);
        this.rCol = r; this.gCol = g; this.bCol = b;
        this.quadSize = size * (0.8f + random.nextFloat() * 0.5f);
        this.startSize = quadSize;
        this.lifetime = life + random.nextInt(Math.max(1, life / 3));
        this.gravity = grav;
        this.hasPhysics = false;
        this.friction = 0.94f;
        this.additive = additive; this.spin = spin;
        if (spin) { this.roll = random.nextFloat() * 6.28f; this.oRoll = roll; }
    }
    @Override public void tick() {
        super.tick();
        float t = (float) age / lifetime;
        this.alpha = Math.max(0, 1 - t * t);
        if (additive) this.quadSize = startSize * (1 - t * 0.5f);
        if (spin) { oRoll = roll; roll += 0.12f; xd += Math.sin(age * 0.2) * 0.003; }
    }
    @Override public ParticleRenderType getRenderType() { return additive ? ADD : ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float pt) { return 15728880; }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet s; private final float r, g, b, size, grav; private final int life; private final boolean add, spin;
        public Provider(SpriteSet s, float r, float g, float b, float size, int life, float grav, boolean add, boolean spin) { this.s = s; this.r = r; this.g = g; this.b = b; this.size = size; this.life = life; this.grav = grav; this.add = add; this.spin = spin; }
        @Override public Particle createParticle(SimpleParticleType t, ClientLevel l, double x, double y, double z, double vx, double vy, double vz) {
            return new GlowParticle(l, x, y, z, vx, vy, vz, s, r, g, b, size, life, grav, add, spin);
        }
    }
}
