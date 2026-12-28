package com.tosak.stormbreaker.client;

import com.tosak.stormbreaker.Network;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ClientState {
    private static final Set<Integer> HAS_AXE = new HashSet<>();
    private static final Set<Integer> FLYING = new HashSet<>();
    private static final Set<Integer> CAPES = new HashSet<>();
    static final List<Effect> EFFECTS = new ArrayList<>();

    record Effect(int type, Vec3 at, long start) {
    }

    private static final Map<Integer, Long> SLAMS = new HashMap<>();
    static final long SLAM_MILLIS = 1000;

    public static void slam(int id) {
        SLAMS.put(id, System.currentTimeMillis());
    }

    /** Milissegundos desde o começo da batida no chão, ou -1. */
    static long slamTime(int id) {
        Long start = SLAMS.get(id);
        if (start == null) return -1;
        long time = System.currentTimeMillis() - start;
        return time < SLAM_MILLIS ? time : -1;
    }

    public static void addEffect(int type, double x, double y, double z) {
        Vec3 at = new Vec3(x, y, z);
        if (type == Network.BIFROST_END) {
            EFFECTS.removeIf(e -> e.type() == Network.BIFROST && e.at().distanceToSqr(at) < 16);
            return;
        }
        EFFECTS.add(new Effect(type, at, System.currentTimeMillis()));
    }

    public static boolean hasCape(int id) {
        return CAPES.contains(id);
    }

    private ClientState() {
    }

    public static void update(int id, boolean hasAxe, boolean cape, boolean flying) {
        if (cape) CAPES.add(id); else CAPES.remove(id);
        if (hasAxe) HAS_AXE.add(id); else HAS_AXE.remove(id);
        if (flying) FLYING.add(id); else FLYING.remove(id);
    }

    public static boolean hasAxe(int id) {
        return HAS_AXE.contains(id);
    }

    public static boolean isFlying(int id) {
        return FLYING.contains(id);
    }

    public static void clear() {
        HAS_AXE.clear();
        FLYING.clear();
        SLAMS.clear();
        CAPES.clear();
        EFFECTS.clear();
    }
}
