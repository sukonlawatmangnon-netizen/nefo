package com.forgottenguardian.net;

import com.forgottenguardian.GuardianMod;
import com.forgottenguardian.Powers;
import com.forgottenguardian.client.ClientFx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public class Net {
    private static final String V = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(GuardianMod.id("main"), () -> V, V::equals, V::equals);

    public static void init() {
        int id = 0;
        CH.registerMessage(id++, Ability.class, (m, b) -> b.writeInt(m.id), b -> new Ability(b.readInt()), Ability::handle);
        CH.registerMessage(id++, Fx.class, (m, b) -> { b.writeInt(m.type); b.writeFloat(m.a); b.writeInt(m.ticks); }, b -> new Fx(b.readInt(), b.readFloat(), b.readInt()), Fx::handle);
    }

    /** Client → server: use hand #id (0-11) or 12 for armor blast. */
    public static class Ability {
        public final int id;
        public Ability(int id) { this.id = id; }
        void handle(Supplier<NetworkEvent.Context> c) {
            NetworkEvent.Context ctx = c.get();
            ctx.enqueueWork(() -> { ServerPlayer p = ctx.getSender(); if (p != null) Powers.playerPress(p, id); });
            ctx.setPacketHandled(true);
        }
    }

    /** Server → client screen effects. type 0 shake, 1 flash, 2 cinematic bars, 3 zoom */
    public static class Fx {
        public final int type; public final float a; public final int ticks;
        public Fx(int type, float a, int ticks) { this.type = type; this.a = a; this.ticks = ticks; }
        void handle(Supplier<NetworkEvent.Context> c) {
            NetworkEvent.Context ctx = c.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientFx.receive(type, a, ticks)));
            ctx.setPacketHandled(true);
        }
    }

    public static void fx(ServerLevel l, Vec3 pos, double radius, int type, float a, int ticks) {
        for (ServerPlayer p : l.players())
            if (p.distanceToSqr(pos) < radius * radius) CH.send(PacketDistributor.PLAYER.with(() -> p), new Fx(type, a, ticks));
    }
}
