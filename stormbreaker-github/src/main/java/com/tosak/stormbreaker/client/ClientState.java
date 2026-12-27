package com.tosak.stormbreaker.client;

import java.util.HashSet;
import java.util.Set;

public final class ClientState {
    private static final Set<Integer> HAS_AXE = new HashSet<>();
    private static final Set<Integer> FLYING = new HashSet<>();

    private ClientState() {
    }

    public static void update(int id, boolean hasAxe, boolean flying) {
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
    }
}
