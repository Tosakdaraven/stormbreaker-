package com.tosak.stormbreaker.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tosak.stormbreaker.Network;
import com.tosak.stormbreaker.StormbreakerItem;
import com.tosak.stormbreaker.StormbreakerMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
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
    private static float pull, pullOld;
    private static boolean handMoved;

    private ClientEvents() {
    }

    @SubscribeEvent
    public static void playerPre(RenderPlayerEvent.Pre event) {
        AxeTip.renderingPlayer = event.getEntity().getId();
    }

    @SubscribeEvent
    public static void playerPost(RenderPlayerEvent.Post event) {
        AxeTip.renderingPlayer = -1;
    }

    /** Primeira pessoa: o machado vai para a frente e puxa o jogador. */
    @SubscribeEvent
    public static void hand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float k = Mth.lerp(event.getPartialTick(), pullOld, pull);
        float side = mc.player.getMainArm() == HumanoidArm.RIGHT ? 1F : -1F;
        float shake = Mth.sin((mc.player.tickCount + event.getPartialTick()) * 1.7F) * 0.008F * k;
        boolean main = event.getHand() == InteractionHand.MAIN_HAND;
        if (main) handMoved = k > 0.001F;
        if (!handMoved) return;
        PoseStack pose = event.getPoseStack();
        if (main) {
            pose.translate(-0.28F * side * k + shake, 0.16F * k + shake, -0.25F * k);
            pose.translate(0.56F * side, -0.52F, -0.72F);
            pose.mulPose(Axis.XP.rotationDegrees(-42F * k));
            pose.translate(-0.56F * side, 0.52F, 0.72F);
        } else { // desfaz para não mexer na outra mão
            pose.translate(0.56F * side, -0.52F, -0.72F);
            pose.mulPose(Axis.XP.rotationDegrees(42F * k));
            pose.translate(-0.56F * side, 0.52F, 0.72F);
            pose.translate(0.28F * side * k - shake, -0.16F * k - shake, 0.25F * k);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || Minecraft.getInstance().player == null) return;
        LocalPlayer self = Minecraft.getInstance().player;
        boolean pulled = self.getAbilities().flying && self.getMainHandItem().is(StormbreakerMod.AXE.get())
                && self.getDeltaMovement().lengthSqr() > 0.02 && !self.isUsingItem();
        pullOld = pull;
        pull = Mth.approach(pull, pulled ? 1F : 0F, 0.12F);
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
            boolean first = player == mc.player && mc.options.getCameraType().isFirstPerson();
            Vec3 from = AxeTip.world(player, first, event.getCamera(), event.getProjectionMatrix(), partial);
            if (from == null) from = muzzle(mc, player, partial);
            Vec3 to = StormbreakerItem.traceBeam(player, partial).getLocation();
            long time = System.currentTimeMillis() / 50L;
            int segments = Math.max(6, (int) (from.distanceTo(to) * 1.5));
            for (int i = 0; i < 3; i++) {
                Bolt.draw(out, pose.last().pose(), from, to, segments, 0.25 + i * 0.3,
                        i == 0 ? 0.028F : 0.01F, time * 31L + i * 101L, 1F, 0.78F, 0.02F);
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
