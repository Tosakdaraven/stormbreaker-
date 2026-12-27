package com.tosak.stormbreaker.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tosak.stormbreaker.Network;
import com.tosak.stormbreaker.StormbreakerItem;
import com.tosak.stormbreaker.StormbreakerMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = StormbreakerMod.ID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || Minecraft.getInstance().player == null) return;
        while (ClientSetup.THROW_KEY.consumeClick()) {
            Network.CHANNEL.sendToServer(new Network.ThrowKey());
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.clear();
    }

    /** Soltar raios não deixa o jogador lento. */
    @SubscribeEvent
    public static void input(MovementInputUpdateEvent event) {
        Player player = event.getEntity();
        if (player.isUsingItem() && player.getUseItem().is(StormbreakerMod.AXE.get())) {
            event.getInput().leftImpulse *= 5F;   // o jogo multiplica por 0.2 ao usar item
            event.getInput().forwardImpulse *= 5F;
        }
    }

    /** Desenha o raio do botão direito, de todos os jogadores visíveis. */
    @SubscribeEvent
    public static void beams(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        for (Player player : mc.level.players()) {
            if (!player.isUsingItem() || !player.getUseItem().is(StormbreakerMod.AXE.get())) continue;
            VertexConsumer out = buffers.getBuffer(RenderType.lightning());
            Vec3 from = muzzle(mc, player, partial);
            Vec3 to = StormbreakerItem.traceBeam(player, partial).getLocation();
            long time = System.currentTimeMillis() / 50L;
            int segments = Math.max(6, (int) (from.distanceTo(to) * 1.5));
            for (int i = 0; i < 3; i++) {
                Bolt.draw(out, pose.last().pose(), from, to, segments, 0.25 + i * 0.3,
                        i == 0 ? 0.035F : 0.012F, time * 31L + i * 101L, 0.4F, 0.7F, 1F);
            }
        }
        pose.popPose();
        buffers.endBatch(RenderType.lightning());
    }

    /** Posição aproximada da cabeça do machado no mundo. */
    private static Vec3 muzzle(Minecraft mc, Player player, float partial) {
        Vec3 look = player.getViewVector(partial);
        float yaw = player.getViewYRot(partial) * ((float) Math.PI / 180F);
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        HumanoidArm arm = player.getUsedItemHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
        double side = arm == HumanoidArm.RIGHT ? 1 : -1;
        boolean firstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();
        return player.getEyePosition(partial)
                .add(right.scale(side * (firstPerson ? 0.4 : 0.38)))
                .add(look.scale(firstPerson ? 0.8 : 1.1))
                .add(0, firstPerson ? 0.0 : -0.15, 0);
    }
}
