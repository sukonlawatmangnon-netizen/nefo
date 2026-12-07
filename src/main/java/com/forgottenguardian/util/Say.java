package com.forgottenguardian.util;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public class Say {
    public static MutableComponent gradient(String text, int c1, int c2, boolean bold) {
        MutableComponent out = Component.empty();
        int n = Math.max(1, text.codePointCount(0, text.length()) - 1);
        int i = 0;
        for (int off = 0; off < text.length(); ) {
            int cp = text.codePointAt(off);
            off += Character.charCount(cp);
            float t = i++ / (float) n;
            int r = (int) (((c1 >> 16) & 255) * (1 - t) + ((c2 >> 16) & 255) * t);
            int g = (int) (((c1 >> 8) & 255) * (1 - t) + ((c2 >> 8) & 255) * t);
            int b = (int) ((c1 & 255) * (1 - t) + (c2 & 255) * t);
            out.append(Component.literal(new String(Character.toChars(cp))).withStyle(Style.EMPTY.withColor(TextColor.fromRgb((r << 16) | (g << 8) | b)).withBold(bold)));
        }
        return out;
    }

    public static MutableComponent sheepName() {
        return Component.literal("✦ ").withStyle(Style.EMPTY.withColor(0xFFD76A))
                .append(gradient("อยากยิ่งใหญ่", 0xFFF2B0, 0xFFB347, true))
                .append(Component.literal(" ✦").withStyle(Style.EMPTY.withColor(0xFFD76A)));
    }

    public static void near(ServerLevel l, Vec3 pos, double r, Component msg) {
        for (ServerPlayer p : l.players()) if (p.distanceToSqr(pos) < r * r) p.sendSystemMessage(msg);
    }

    public static void title(ServerLevel l, Vec3 pos, double r, Component title, Component sub, int in, int stay, int out) {
        for (ServerPlayer p : l.players()) {
            if (p.distanceToSqr(pos) > r * r) continue;
            p.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
            p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
        }
    }

    public static void bar(ServerPlayer p, Component c) { p.displayClientMessage(c, true); }
}
