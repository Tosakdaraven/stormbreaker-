package com.tosak.stormbreaker.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Desenha um raio em zigue-zague (use com RenderType.lightning()). */
public final class Bolt {
    private Bolt() {
    }

    public static void draw(VertexConsumer out, Matrix4f pose, Vec3 from, Vec3 to, int segments,
                            double jitter, float width, long seed, float r, float g, float b) {
        RandomSource random = RandomSource.create(seed);
        Vec3 previous = from;
        for (int i = 1; i <= segments; i++) {
            Vec3 point = from.lerp(to, i / (double) segments);
            if (i < segments) {
                double t = i / (double) segments;
                double spread = jitter * Math.min(1.0, Math.min(t, 1.0 - t) * 4.0); // fecha nas pontas
                point = point.add((random.nextDouble() - 0.5) * spread, (random.nextDouble() - 0.5) * spread,
                        (random.nextDouble() - 0.5) * spread);
            }
            segment(out, pose, previous, point, width * 2.5F, r, g, b, 0.25F); // brilho
            segment(out, pose, previous, point, width, 1F, 0.9F, 0.25F, 0.85F);  // miolo
            previous = point;
        }
    }

    private static void segment(VertexConsumer out, Matrix4f pose, Vec3 a, Vec3 b, float width,
                                float r, float g, float bl, float alpha) {
        Vec3 dir = b.subtract(a).normalize();
        Vec3 side = dir.cross(Math.abs(dir.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0)).normalize();
        Vec3 up = dir.cross(side);
        for (Vec3 s : new Vec3[]{side.scale(width), up.scale(width)}) {
            Vec3[] quad = {a.subtract(s), a.add(s), b.add(s), b.subtract(s)};
            for (int i = 0; i < 4; i++) vertex(out, pose, quad[i], r, g, bl, alpha);
            for (int i = 3; i >= 0; i--) vertex(out, pose, quad[i], r, g, bl, alpha);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, Vec3 p, float r, float g, float b, float a) {
        out.vertex(pose, (float) p.x, (float) p.y, (float) p.z).color(r, g, b, a).endVertex();
    }
}
