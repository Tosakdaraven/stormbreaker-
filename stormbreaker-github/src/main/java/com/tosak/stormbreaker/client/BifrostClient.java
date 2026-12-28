package com.tosak.stormbreaker.client;

import com.tosak.stormbreaker.Network;
import net.minecraft.client.Minecraft;

/** A subida pela luz e a escolha do destino, no lado do jogador. */
public final class BifrostClient {
    private static int ticks = -1;
    private static boolean shown;

    private BifrostClient() {
    }

    public static void open() {
        ticks = 0;
        shown = false;
    }

    static boolean active() {
        return ticks >= 0;
    }

    /** Velocidade de subida: sobe por cerca de 2 segundos e depois paira. */
    static double lift() {
        return ticks < 40 ? 0.22 : 0.0;
    }

    static void tick() {
        if (ticks < 0) return;
        ticks++;
        Minecraft mc = Minecraft.getInstance();
        if (ticks >= 35 && !shown && mc.screen == null) {
            shown = true;
            mc.setScreen(new BifrostScreen());
        }
        if (ticks > 650) reset();
    }

    static void choose(int destination) {
        if (ticks < 0) return;
        ticks = -1;
        Network.CHANNEL.sendToServer(new Network.BifrostChoice(destination));
    }

    static void reset() {
        ticks = -1;
    }
}
