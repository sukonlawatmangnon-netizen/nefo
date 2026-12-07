package com.forgottenguardian;

import com.forgottenguardian.entity.*;
import com.forgottenguardian.net.Net;
import com.forgottenguardian.util.Say;
import com.forgottenguardian.util.Scheduler;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Story logic for the companion sheep: spawning, warnings, betrayal and rewards. */
public class Companion {
    private static int missing;
    private static final String[] KILL_LINES = {
            "แกะ 'อยากยิ่งใหญ่' ล้มลง… ดวงตาของมันไม่ได้โกรธ มันแค่เศร้า",
            "มันลุกขึ้นมาอีกครั้ง… และเดินตามเจ้าเหมือนเดิม ราวกับให้อภัย",
            "ขนสีเทาของมันเริ่มหม่นลง… มันยังคงไม่โต้ตอบ",
            "ลมในป่าไกลๆ เริ่มกระซิบ… ราวกับมีใครกำลังนับ",
            "ครบห้าครั้งแล้ว… ไม่มีอะไรเกิดขึ้น  ยัง.",
            "ดวงตามันมองเจ้านิ่งๆ… ไม่มีเสียงร้องอีกต่อไป",
            "พื้นดินสั่นไหวเบาๆ… ป่าทั้งผืนกำลังเฝ้ามองเจ้า",
            "§cมันไม่ได้เศร้าอีกแล้ว… มันกำลังจำ ทุกครั้ง ที่เจ้าทำ",
            "§4§lอย่าทำอีก… ครั้งต่อไป ไม่มีใครช่วยเจ้าได้"};

    public static void spawnFor(ServerPlayer p, boolean quiet) {
        ServerLevel l = p.serverLevel();
        GreatSheepEntity s = ModEntities.GREAT_SHEEP.get().create(l);
        if (s == null) return;
        Vec3 pos = p.position().add(p.getLookAngle().multiply(2, 0, 2));
        s.moveTo(pos.x, p.getY(), pos.z, p.getYRot() + 180, 0);
        s.tame(p);
        s.tracked = true;
        s.setCustomName(Say.sheepName());
        s.setCustomNameVisible(true);
        l.addFreshEntity(s);
        GuardianData d = GuardianData.get(l.getServer());
        d.sheep = s.getUUID(); d.respawnTimer = -1; d.dirty(); missing = 0;
        Vfx.p(l, ModParticles.GLOW_GOLD.get(), pos.x, p.getY() + 1, pos.z, 30, 0.5, 0.8, 0.5, 0.1);
        Vfx.ring(l, ModParticles.SPARK_GOLD.get(), new Vec3(pos.x, p.getY() + 0.1, pos.z), 1, 20, 0.2);
        if (!quiet) p.sendSystemMessage(Component.empty().append(Say.sheepName()).append(Component.literal(" ▸ ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal("แกะสีเทาตัวหนึ่งเดินมาหยุดข้างเจ้า… มันจะติดตามเจ้าไปจนจบเกม  อย่าทำร้ายมัน").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
    }

    public static void sheepHit(ServerPlayer p) {
        GuardianData d = GuardianData.get(p.server);
        if (d.state != GuardianData.COMPANION) return;
        d.hits++; d.dirty();
        Say.bar(p, Component.literal("⚠ อย่าทำร้ายเพื่อนของเจ้า…  ความเชื่อใจของมันกำลังแตกร้าว  (ฆ่าไปแล้ว " + d.kills + "/10)").withStyle(d.kills >= 5 ? ChatFormatting.RED : ChatFormatting.GOLD, ChatFormatting.BOLD));
        if (d.hits == 1) p.sendSystemMessage(Component.literal("⚠ เจ้าทำร้ายมันเป็นครั้งแรก… สายตาของมันเปลี่ยนไป ผลตอบแทนแห่งมิตรภาพจะไม่มาถึงอีกแล้ว").withStyle(ChatFormatting.YELLOW));
    }

    public static void sheepDied(ServerLevel l, GreatSheepEntity s, DamageSource src) {
        GuardianData d = GuardianData.get(l.getServer());
        if (d.state != GuardianData.COMPANION) return;
        Vec3 pos = s.position();
        if (src.getEntity() instanceof ServerPlayer killer) {
            d.kills++; d.dirty();
            if (d.kills >= 10) { transform(l, pos, killer); return; }
            Component warn = Component.empty().append(Say.sheepName()).append(Component.literal(" ▸ ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal(KILL_LINES[d.kills - 1]).withStyle(d.kills >= 6 ? ChatFormatting.RED : ChatFormatting.GRAY));
            Say.near(l, pos, 128, warn);
            Say.near(l, pos, 128, Component.literal("☠ จำนวนครั้งที่เจ้าฆ่ามัน: " + d.kills + " / 10").withStyle(d.kills >= 5 ? ChatFormatting.DARK_RED : ChatFormatting.GOLD, ChatFormatting.BOLD));
            Say.title(l, pos, 128, Component.literal(d.kills >= 5 ? "☠ " + d.kills + " / 10 ☠" : "คำเตือน"), Component.literal(d.kills >= 5 ? "มันกำลังจดจำ…" : "มันเป็นเพื่อนเจ้า").withStyle(ChatFormatting.GRAY), 5, 40, 15);
            if (d.kills >= 5) { Net.fx(l, pos, 60, 0, 0.3f + d.kills * 0.08f, 20); Vfx.sound(l, ModSounds.GONG.get(), pos, 2f + d.kills * 0.3f, 0.5f); }
            if (d.kills >= 8) Net.fx(l, pos, 60, 1, 0.3f, 15);
        }
        d.respawnTimer = 60; d.dirty();
    }

    private static void transform(ServerLevel l, Vec3 pos, ServerPlayer killer) {
        GuardianData d = GuardianData.get(l.getServer());
        d.state = GuardianData.BOSS; d.respawnTimer = -1; d.dirty();
        Component name = Component.empty().append(Say.sheepName()).append(Component.literal(" ▸ ").withStyle(ChatFormatting.DARK_GRAY));
        Say.near(l, pos, 128, name.copy().append(Component.literal("พอแล้ว…").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC)));
        Net.fx(l, pos, 100, 2, 0, 120); Net.fx(l, pos, 100, 0, 1f, 60);
        Vfx.sound(l, ModSounds.GONG.get(), pos, 12f, 0.4f);
        Scheduler.later(30, () -> Say.near(l, pos, 128, name.copy().append(Component.literal("ข้าจะไม่ทนอีกต่อไป!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD, ChatFormatting.ITALIC))));
        for (int i = 0; i < 8; i++) {
            final int k = i;
            Scheduler.later(i * 8, () -> {
                Vfx.ring(l, ModParticles.GLOW_RED.get(), pos.add(0, 0.2, 0), 1 + k * 0.7, 30, 0.1);
                Vfx.p(l, ModParticles.GLOW_WHITE.get(), pos.x, pos.y + 1 + k * 0.4, pos.z, 10, 0.4, 0.4, 0.4, 0.2);
            });
        }
        Scheduler.later(60, () -> {
            LightningBolt b = EntityType.LIGHTNING_BOLT.create(l);
            if (b != null) { b.moveTo(pos); b.setVisualOnly(true); l.addFreshEntity(b); }
            Net.fx(l, pos, 100, 1, 1f, 30);
        });
        Scheduler.later(66, () -> spawnBoss(l, ModEntities.FORGOTTEN_ONE.get(), pos, false));
    }

    public static <T extends BossBase> T spawnBoss(ServerLevel l, EntityType<T> type, Vec3 pos, boolean wrath) {
        T e = type.create(l);
        if (e == null) return null;
        e.moveTo(pos.x, pos.y, pos.z, 0, 0);
        if (wrath) e.setWrath(true);
        l.addFreshEntity(e);
        return e;
    }

    /** Called every second from the server tick. */
    public static void manage(MinecraftServer server) {
        GuardianData d = GuardianData.get(server);
        if (!d.spawned || d.state != GuardianData.COMPANION || d.owner == null) return;
        ServerPlayer owner = server.getPlayerList().getPlayer(d.owner);
        if (owner == null || owner.isSpectator()) return;
        if (d.respawnTimer > 0) {
            d.respawnTimer -= 20;
            if (d.respawnTimer <= 0) {
                spawnFor(owner, true);
                owner.sendSystemMessage(Component.empty().append(Say.sheepName()).append(Component.literal(" ▸ ").withStyle(ChatFormatting.DARK_GRAY))
                        .append(Component.literal("แกะลุกขึ้นอีกครั้ง… มันเดินกลับมาข้างเจ้า ไม่พูดอะไรสักคำ").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
            }
            return;
        }
        var e = owner.serverLevel().getEntity(d.sheep == null ? new java.util.UUID(0, 0) : d.sheep);
        if (e instanceof GreatSheepEntity g && g.isAlive()) missing = 0;
        else if (++missing >= 4) spawnFor(owner, true);
    }

    public static void endingReward(ServerLevel l, Player dragonKiller) {
        MinecraftServer server = l.getServer();
        GuardianData d = GuardianData.get(server);
        if (!d.spawned || d.state != GuardianData.COMPANION || d.kills > 0 || d.hits > 0 || d.rewardGiven) return;
        ServerPlayer owner = server.getPlayerList().getPlayer(d.owner);
        if (owner == null) return;
        d.rewardGiven = true; d.dirty();
        Item[] items = {ModItems.FUTURE_HELMET.get(), ModItems.FUTURE_CHEST.get(), ModItems.FUTURE_LEGS.get(), ModItems.FUTURE_BOOTS.get(), ModItems.FUTURE_BLADE.get()};
        Scheduler.later(120, () -> {
            Vec3 p = owner.position();
            Net.fx(owner.serverLevel(), p, 60, 1, 0.8f, 40);
            Vfx.sound(owner.serverLevel(), ModSounds.CHIME.get(), p, 6f, 0.8f);
            Vfx.p(owner.serverLevel(), ModParticles.GLOW_CYAN.get(), p.x, p.y + 1, p.z, 80, 1, 1.5, 1, 0.2);
            Vfx.ring(owner.serverLevel(), ModParticles.SPARK_CYAN.get(), p, 1, 40, 0.5);
            Component n = Component.empty().append(Say.sheepName()).append(Component.literal(" ▸ ").withStyle(ChatFormatting.DARK_GRAY));
            owner.sendSystemMessage(n.copy().append(Component.literal("เจ้าไม่เคยทำร้ายข้าเลยสักครั้ง… ตลอดการเดินทางนี้").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC)));
            owner.sendSystemMessage(n.copy().append(Component.literal("รับของขวัญจากอนาคตนี้ไป… เกราะที่จะพาเจ้าบินได้ตามใจ").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC)));
            for (Item it : items) { ItemStack st = new ItemStack(it); if (!owner.getInventory().add(st)) owner.drop(st, false); }
            Say.title(owner.serverLevel(), p, 60, Say.gradient("ของขวัญจากอนาคต", 0xBFFFF0, 0x3CFFD8, true), Component.literal("เกราะจากอนาคต + ดาบแห่งอนาคต").withStyle(ChatFormatting.GRAY), 10, 70, 30);
        });
    }
}
