package com.tosak.stormbreaker.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/** Guarda onde a cabeça do machado foi desenhada, para o raio sair exatamente dela. */
public final class AxeTip {
    private record Point(Vector3f view, long time) {
    }

    private static Point firstPerson;
    private static final Map<Integer, Point> THIRD_PERSON = new HashMap<>();
    /** Jogador que está sendo desenhado agora (-1 = nenhum). */
    static int renderingPlayer = -1;

    private AxeTip() {
    }

    static void capture(ItemDisplayContext context, PoseStack pose) {
        Point point = new Point(pose.last().pose().transformPosition(0.49F, 0.86F, 0.5F, new Vector3f()),
                System.currentTimeMillis());
        if (context.firstPerson()) firstPerson = point;
        else if (renderingPlayer >= 0 && (context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND)) THIRD_PERSON.put(renderingPlayer, point);
    }

    /** Posição no mundo, ou null se o machado não foi desenhado há pouco. */
    static Vec3 world(Player player, boolean isFirstPerson, Camera camera, Matrix4f projection, float partial) {
        Point point = isFirstPerson ? firstPerson : THIRD_PERSON.get(player.getId());
        if (point == null || System.currentTimeMillis() - point.time() > 250) return null;
        float x = point.view().x(), y = point.view().y(), z = point.view().z();
        if (isFirstPerson) {
            // a mão é desenhada com campo de visão fixo de 70 graus; o mundo usa o do jogador
            float scale = (float) (1.0 / (projection.m11() * Math.tan(Math.toRadians(35))));
            x *= scale;
            y *= scale;
        }
        Vector3f offset = new Vector3f(camera.getLeftVector()).mul(-x)
                .add(new Vector3f(camera.getUpVector()).mul(y))
                .add(new Vector3f(camera.getLookVector()).mul(-z));
        Vec3 result = camera.getPosition().add(offset.x(), offset.y(), offset.z());
        return result.distanceToSqr(player.getEyePosition(partial)) < 9 ? result : null;
    }
}
