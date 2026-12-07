package com.forgottenguardian;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/** Per-world state shared by every player (only one sheep exists in a world). */
public class GuardianData extends SavedData {
    public static final int COMPANION = 0, BOSS = 1, DEFEATED = 2;
    public boolean spawned;
    public UUID owner, sheep;
    public int kills, hits, state, respawnTimer = -1;
    public boolean rewardGiven;

    public static GuardianData get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(GuardianData::load, GuardianData::new, "forgotten_guardian");
    }
    public GuardianData() {}
    public static GuardianData load(CompoundTag t) {
        GuardianData d = new GuardianData();
        d.spawned = t.getBoolean("spawned");
        if (t.hasUUID("owner")) d.owner = t.getUUID("owner");
        if (t.hasUUID("sheep")) d.sheep = t.getUUID("sheep");
        d.kills = t.getInt("kills"); d.hits = t.getInt("hits"); d.state = t.getInt("state");
        d.respawnTimer = t.getInt("respawn"); d.rewardGiven = t.getBoolean("reward");
        return d;
    }
    @Override public CompoundTag save(CompoundTag t) {
        t.putBoolean("spawned", spawned);
        if (owner != null) t.putUUID("owner", owner);
        if (sheep != null) t.putUUID("sheep", sheep);
        t.putInt("kills", kills); t.putInt("hits", hits); t.putInt("state", state);
        t.putInt("respawn", respawnTimer); t.putBoolean("reward", rewardGiven);
        return t;
    }
    public void dirty() { setDirty(); }
    public void reset() { spawned = false; owner = null; sheep = null; kills = 0; hits = 0; state = COMPANION; respawnTimer = -1; rewardGiven = false; setDirty(); }
}
