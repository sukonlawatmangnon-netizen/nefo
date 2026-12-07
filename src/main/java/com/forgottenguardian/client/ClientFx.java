package com.forgottenguardian.client;

import com.forgottenguardian.GuardianMod;
import com.forgottenguardian.ModSounds;
import com.forgottenguardian.entity.BossBase;
import com.forgottenguardian.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.List;

/** Client-only effects: camera shake, white flashes, cinematic bars, ornate boss bars and boss music. */
@Mod.EventBusSubscriber(modid = GuardianMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ClientFx {
    static float shake; static int shakeT, shakeTotal = 1;
    static int flashT, flashTotal = 1; static float flashA;
    static int barsT, barsTotal = 1;
    static float lag = 1f, shown = 1f;
    static BossMusic music;

    public static void receive(int type, float a, int ticks) {
        switch (type) {
            case 0 -> { if (a >= shake * shakeT / Math.max(1, shakeTotal)) { shake = a; shakeT = ticks; shakeTotal = Math.max(1, ticks); } }
            case 1 -> { flashA = a; flashT = ticks; flashTotal = Math.max(1, ticks); }
            case 2 -> { barsT = ticks; barsTotal = Math.max(1, ticks); }
            default -> {}
        }
    }

    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles e) {
        if (shakeT <= 0) return;
        float k = (shakeT / (float) shakeTotal) * shake;
        RandomSource r = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.random : RandomSource.create();
        e.setYaw(e.getYaw() + (r.nextFloat() - 0.5f) * k * 4f);
        e.setPitch(e.getPitch() + (r.nextFloat() - 0.5f) * k * 4f);
        e.setRoll(e.getRoll() + (r.nextFloat() - 0.5f) * k * 3f);
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (shakeT > 0) shakeT--;
        if (flashT > 0) flashT--;
        if (barsT > 0) barsT--;
        if (mc.level == null || mc.player == null) return;
        for (int i = 0; i < ClientSetup.KEYS.length; i++)
            while (ClientSetup.KEYS[i].consumeClick()) if (mc.screen == null) Net.CH.sendToServer(new Net.Ability(i));
        BossBase b = nearest(mc);
        if (b != null && b.phase() >= 2 && (music == null || music.isStopped())) {
            SoundEvent s = b.phase() == 3 ? ModSounds.THEME_TRUE.get() : ModSounds.THEME_ANCIENT.get();
            mc.getMusicManager().stopPlaying();
            music = new BossMusic(b, s);
            mc.getSoundManager().play(music);
        }
    }

    static BossBase nearest(Minecraft mc) {
        List<BossBase> l = mc.level.getEntitiesOfClass(BossBase.class, mc.player.getBoundingBox().inflate(180), x -> x.isAlive() || x.deathTime < 400);
        return l.stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(mc.player))).orElse(null);
    }

    static class BossMusic extends AbstractTickableSoundInstance {
        final BossBase boss;
        BossMusic(BossBase b, SoundEvent s) {
            super(s, SoundSource.RECORDS, SoundInstance.createUnseededRandom());
            boss = b; looping = true; delay = 0; volume = 0.85f; relative = true; attenuation = Attenuation.NONE;
        }
        @Override public void tick() {
            if (boss.isRemoved()) { stop(); return; }
            volume = boss.isDeadOrDying() ? Math.max(0f, 0.85f - boss.deathTime / 240f) : 0.85f;
        }
    }

    @SubscribeEvent public static void overlay(RenderGuiOverlayEvent.Post e) {
        if (e.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        if (flashT > 0) {
            float a = flashA * (flashT / (float) flashTotal);
            g.fill(0, 0, w, h, ((int) (Mth.clamp(a, 0, 1) * 255) << 24) | 0xFFFFFF);
        }
        if (barsT > 0) {
            float in = Math.min(1f, Math.min(barsT, barsTotal - barsT) / 15f);
            int bh = (int) (h * 0.13f * in);
            g.fill(0, 0, w, bh, 0xFF000000);
            g.fill(0, h - bh, w, h, 0xFF000000);
        }
        if (mc.level == null || mc.player == null || mc.options.hideGui) return;
        BossBase b = nearest(mc);
        if (b == null) return;
        drawBossBar(g, mc.font, b, w, barsT > 0 ? (int) (h * 0.13f) + 6 : 12);
    }

    private static void drawBossBar(GuiGraphics g, Font font, BossBase b, int sw, int top) {
        int ph = b.phase();
        float hp = Mth.clamp(b.getHealth() / b.getMaxHealth(), 0, 1);
        shown += (hp - shown) * 0.2f;
        if (lag < shown) lag = shown; else lag += (shown - lag) * 0.03f;
        float time = (b.tickCount + Minecraft.getInstance().getFrameTime());
        int bw = ph == 3 ? 340 : ph == 2 ? 300 : 260, bh = ph == 3 ? 11 : 9;
        int x = (sw - bw) / 2, y = top + 13;
        int c1, c2, glow, trim;
        if (ph == 1) { c1 = 0xFFF2E6C8; c2 = 0xFF9A8250; glow = 0xFFE8D6A0; trim = 0xFFB8A070; }
        else if (ph == 2) { c1 = 0xFFFF5A5A; c2 = 0xFF6A0E1C; glow = 0xFFFF2A3C; trim = 0xFFD8D0C0; }
        else { c1 = 0xFFFFE08A; c2 = 0xFF7A2CFF; glow = 0xFFFF4A8A; trim = 0xFFFFD76A; }
        // name
        Component name = b.bossName();
        int tw = font.width(name);
        g.drawString(font, name, (sw - tw) / 2, top - 1, 0xFFFFFFFF, true);
        // frame
        g.fill(x - 3, y - 3, x + bw + 3, y + bh + 3, 0xCC000000);
        g.fill(x - 2, y - 2, x + bw + 2, y + bh + 2, trim);
        g.fill(x - 1, y - 1, x + bw + 1, y + bh + 1, 0xFF0A0710);
        // lag (damage trail)
        g.fill(x, y, x + (int) (bw * lag), y + bh, 0xFFE8E8E8);
        // main fill
        int fw = (int) (bw * shown);
        g.fillGradient(x, y, x + fw, y + bh, c1, c2);
        if (ph == 3) { // horizontal rainbow of the twelve hands over the fill
            for (int i = 0; i < fw; i += 2) {
                float hue = (i / (float) bw + time * 0.01f) % 1f;
                int rgb = java.awt.Color.HSBtoRGB(hue, 0.55f, 1f) & 0xFFFFFF;
                g.fill(x + i, y, x + i + 2, y + 2, 0x80000000 | rgb);
            }
        }
        // shimmer
        int sx = x + (int) ((time * 3) % (bw + 60)) - 30;
        for (int i = 0; i < 14; i++) {
            int px = sx + i; if (px < x || px >= x + fw) continue;
            g.fill(px, y, px + 1, y + bh, ((int) (60 * (1 - Math.abs(i - 7) / 7f)) << 24) | 0xFFFFFF);
        }
        g.fill(x, y, x + fw, y + 1, 0x66FFFFFF);
        // notches
        int notches = ph == 1 ? 6 : ph == 2 ? 10 : 12;
        for (int i = 1; i < notches; i++) g.fill(x + bw * i / notches, y, x + bw * i / notches + 1, y + bh, 0xAA000000);
        // ornaments
        float pulse = 0.6f + 0.4f * Mth.sin(time * 0.2f);
        int ga = ((int) (255 * pulse) << 24) | (glow & 0xFFFFFF);
        for (int s = 0; s < 2; s++) {
            int cx = s == 0 ? x - 12 : x + bw + 12, cy = y + bh / 2;
            for (int i = 0; i < 7; i++) g.fill(cx - (6 - Math.abs(i - 3) * 2 + (i == 3 ? 0 : 0)) / 2 - 3 + Math.abs(i - 3), cy - 3 + i, cx + 4 - Math.abs(i - 3), cy - 2 + i, i == 3 ? ga : trim);
            g.fill(cx - 1, cy - 1, cx + 1, cy + 1, ga);
            int dir = s == 0 ? -1 : 1;
            g.fill(cx + dir * 8, cy, cx + dir * (ph == 3 ? 40 : 22), cy + 1, trim);
        }
        if (ph >= 2) for (int i = 0; i < (ph == 3 ? 6 : 3); i++) g.fill(x + bw / 2 - 40 + i * 14, y + bh + 4, x + bw / 2 - 34 + i * 14, y + bh + 5, ga);
        String roman = ph == 1 ? "I" : ph == 2 ? "II" : "III";
        String txt = "PHASE " + roman + (b.isWrath() ? "  ·  โทสะ" : "") + "   " + (int) Math.ceil(b.getHealth()) + " / " + (int) b.getMaxHealth();
        g.drawString(font, txt, (sw - font.width(txt)) / 2, y + bh + 7, trim, true);
    }
}
