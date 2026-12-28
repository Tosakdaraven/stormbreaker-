package com.tosak.stormbreaker.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tosak.stormbreaker.StormbreakerMod;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Capa vermelha + raios amarelos em volta da skin. */
public class ThorLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation CAPE = StormbreakerMod.rl("textures/entity/cape.png");
    private static final int SEGMENTS = 14;

    public ThorLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float age,
                       float headYaw, float headPitch) {
        if (player.isInvisible()) return;
        if (ClientState.hasCape(player.getId())) cape(pose, buffers, light, player, partialTick, age);
        if (ClientState.hasAxe(player.getId())) aura(pose, buffers, player, age);
    }

    private void cape(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                      float partialTick, float age) {
        double dx = Mth.lerp(partialTick, player.xCloakO, player.xCloak) - Mth.lerp(partialTick, player.xo, player.getX());
        double dz = Mth.lerp(partialTick, player.zCloakO, player.zCloak) - Mth.lerp(partialTick, player.zo, player.getZ());
        float body = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        double forward = dx * Mth.sin(body) - dz * Mth.cos(body);
        float lift = (float) Mth.clamp(forward * 1.6, 0.0, 1.1); // quanto a capa levanta ao correr
        if (ClientState.isFlying(player.getId())) lift = Math.min(lift, 0.35F);

        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(CAPE));
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0F);
        float step = 1.8F / SEGMENTS;
        boolean flying = ClientState.isFlying(player.getId());
        float y = 0.0F, z = player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? 0.17F : 0.22F, half = 0.27F;
        for (int i = 0; i < SEGMENTS; i++) {
            float t = (i + 1) / (float) SEGMENTS;
            float angle = 0.08F + lift * (0.4F + t * 0.6F) + Mth.sin(age * 0.18F - i * 0.7F) * (0.03F + lift * 0.12F) * t;
            float nextY = y + Mth.cos(angle) * step;
            float nextZ = z + Mth.sin(angle) * step;
            if (!flying && nextY > 1.46F) { // chegou no chão
                nextY = 1.46F;
                nextZ = z + step;
            }
            float nextHalf = 0.28F + 0.18F * t;
            float v0 = i / (float) SEGMENTS, v1 = t;
            vertex(out, matrix, normal, -half, y, z, 0, v0, overlay, light);
            vertex(out, matrix, normal, half, y, z, 1, v0, overlay, light);
            vertex(out, matrix, normal, nextHalf, nextY, nextZ, 1, v1, overlay, light);
            vertex(out, matrix, normal, -nextHalf, nextY, nextZ, 0, v1, overlay, light);
            y = nextY;
            z = nextZ;
            half = nextHalf;
        }
        pose.popPose();
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Matrix3f normal, float x, float y, float z,
                               float u, float v, int overlay, int light) {
        out.vertex(matrix, x, y, z).color(255, 255, 255, 255).uv(u, v).overlayCoords(overlay).uv2(light)
                .normal(normal, 0, 0, 1).endVertex();
    }

    private void aura(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player, float age) {
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        long time = (long) (age / 2F);
        RandomSource random = RandomSource.create(time * 7919L + player.getId());
        // espaço do modelo: y = -0.5 é o topo da cabeça, y = 1.5 são os pés
        for (int i = 0; i < 5; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double y = -0.4 + random.nextDouble() * 1.5;
            Vec3 from = new Vec3(Math.cos(angle) * 0.45, y, Math.sin(angle) * 0.3);
            double next = angle + (random.nextDouble() - 0.5) * 2.0;
            Vec3 to = new Vec3(Math.cos(next) * 0.45, y + 0.2 + random.nextDouble() * 0.3, Math.sin(next) * 0.3);
            Bolt.draw(out, pose.last().pose(), from, to, 4, 0.18, 0.006F, random.nextLong(), 1F, 0.85F, 0.1F);
        }
    }
}
