package com.forgottenguardian.util;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Tiny server-side task scheduler. A task returns true when finished. */
public class Scheduler {
    private static final List<Object[]> TASKS = new ArrayList<>();
    private static final List<Object[]> NEW = new ArrayList<>();

    public static void later(int delay, Runnable r) {
        NEW.add(new Object[]{delay, (BooleanSupplier) () -> { r.run(); return true; }});
    }
    /** Runs every tick starting after delay until task returns true. */
    public static void repeat(int delay, BooleanSupplier t) { NEW.add(new Object[]{delay, t}); }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        TASKS.addAll(NEW); NEW.clear();
        for (int i = TASKS.size() - 1; i >= 0; i--) {
            Object[] t = TASKS.get(i);
            int d = (Integer) t[0];
            if (d > 0) { t[0] = d - 1; continue; }
            boolean done;
            try { done = ((BooleanSupplier) t[1]).getAsBoolean(); } catch (Throwable ex) { done = true; ex.printStackTrace(); }
            if (done) TASKS.remove(i);
        }
    }
}
