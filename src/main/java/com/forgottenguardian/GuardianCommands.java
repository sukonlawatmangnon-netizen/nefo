package com.forgottenguardian;

import com.forgottenguardian.entity.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;

public class GuardianCommands {
    public static void register(RegisterCommandsEvent ev) {
        ev.getDispatcher().register(Commands.literal("forgotten").requires(s -> s.hasPermission(2))
                .then(Commands.literal("summon_final").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Vec3 pos = p.position().add(p.getLookAngle().multiply(24, 0, 24));
                    var b = Companion.spawnBoss(p.serverLevel(), ModEntities.TRUE_GUARDIAN.get(), new Vec3(pos.x, p.getY(), pos.z), true);
                    c.getSource().sendSuccess(() -> Component.literal("☯ เรียก 'ผู้พิทักษ์แท้จริง' (โทสะ) — พลังและความอึดมหาศาล จะโจมตีเฉพาะผู้ที่ทำร้ายมัน และสิ่งมีชีวิตทุกตัวจะเป็นศัตรูกับมัน"), true);
                    return 1;
                }))
                .then(Commands.literal("summon").then(Commands.argument("phase", IntegerArgumentType.integer(1, 3)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int ph = IntegerArgumentType.getInteger(c, "phase");
                    Vec3 pos = p.position().add(p.getLookAngle().multiply(10 + ph * 6, 0, 10 + ph * 6));
                    Vec3 at = new Vec3(pos.x, p.getY(), pos.z);
                    if (ph == 1) Companion.spawnBoss(p.serverLevel(), ModEntities.FORGOTTEN_ONE.get(), at, false);
                    else if (ph == 2) Companion.spawnBoss(p.serverLevel(), ModEntities.ANCIENT_GUARDIAN.get(), at, false);
                    else Companion.spawnBoss(p.serverLevel(), ModEntities.TRUE_GUARDIAN.get(), at, false);
                    return 1;
                })))
                .then(Commands.literal("sheep").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    GuardianData d = GuardianData.get(p.server);
                    d.spawned = true; d.owner = p.getUUID(); d.state = GuardianData.COMPANION; d.dirty();
                    Companion.spawnFor(p, false);
                    return 1;
                }))
                .then(Commands.literal("setkills").then(Commands.argument("n", IntegerArgumentType.integer(0, 9)).executes(c -> {
                    GuardianData d = GuardianData.get(c.getSource().getServer());
                    d.kills = IntegerArgumentType.getInteger(c, "n"); d.dirty();
                    return 1;
                })))
                .then(Commands.literal("reset").executes(c -> {
                    GuardianData.get(c.getSource().getServer()).reset();
                    c.getSource().sendSuccess(() -> Component.literal("รีเซ็ตสถานะแกะแล้ว (ล็อกอินใหม่หรือใช้ /forgotten sheep เพื่อเรียกแกะ)"), true);
                    return 1;
                }))
                .then(Commands.literal("status").executes(c -> {
                    GuardianData d = GuardianData.get(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("kills=" + d.kills + "/10 hits=" + d.hits + " state=" + d.state + " reward=" + d.rewardGiven), false);
                    return 1;
                })));
    }
}
