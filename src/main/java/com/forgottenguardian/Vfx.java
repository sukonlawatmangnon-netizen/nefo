package com.forgottenguardian;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

public class Vfx {
    public static void p(ServerLevel l, ParticleOptions o, double x, double y, double z, int n, double dx, double dy, double dz, double sp) {
        for (ServerPlayer pl : l.players())
            if (pl.distanceToSqr(x, y, z) < 150 * 150) l.sendParticles(pl, o, true, x, y, z, n, dx, dy, dz, sp);
    }
    public static void p(ServerLevel l, ParticleOptions o, Vec3 v, int n, double spread, double sp) { p(l, o, v.x, v.y, v.z, n, spread, spread, spread, sp); }

    /** horizontal ring of particles that flings outward */
    public static void ring(ServerLevel l, ParticleOptions o, Vec3 c, double r, int n, double speed) {
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            double cx = Math.cos(a), cz = Math.sin(a);
            p(l, o, c.x + cx * r, c.y, c.z + cz * r, 0, cx, 0.02, cz, speed);
        }
    }
    public static void line(ServerLevel l, ParticleOptions o, Vec3 a, Vec3 b, double step, double jitter) {
        Vec3 d = b.subtract(a); double len = d.length(); if (len < 0.01) return; d = d.scale(1 / len);
        for (double t = 0; t < len; t += step) { Vec3 q = a.add(d.scale(t)); p(l, o, q.x, q.y, q.z, 1, jitter, jitter, jitter, 0); }
    }
    public static void sound(ServerLevel l, SoundEvent s, Vec3 pos, float vol, float pitch) {
        l.playSound(null, pos.x, pos.y, pos.z, s, SoundSource.HOSTILE, vol, pitch);
    }
}
