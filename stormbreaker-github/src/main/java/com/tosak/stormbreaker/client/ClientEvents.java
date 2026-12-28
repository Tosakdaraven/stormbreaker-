package com.tosak.stormbreaker.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Matrix4f;
import com.tosak.stormbreaker.CuriosCompat;
import com.tosak.stormbreaker.Network;
import com.tosak.stormbreaker.StormbreakerItem;
import com.tosak.stormbreaker.StormbreakerMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.Input;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ContainerScreenEvent;
import net.minecraftforge.client.event.ScreenEvent;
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

    /** Primeira pessoa: ergue a arma e bate no chão. */
    @SubscribeEvent
    public static void slamHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getHand() != InteractionHand.MAIN_HAND) return;
        long ms = ClientState.slamTime(mc.player.getId());
        if (ms < 0) return;
        float raise = Mth.clamp(ms / 300F, 0F, 1F);
        float hit = Mth.clamp((ms - 350) / 150F, 0F, 1F);
        float out = Mth.clamp((ClientState.SLAM_MILLIS - ms) / 200F, 0F, 1F);
        event.getPoseStack().translate(0, (0.35F * raise - 0.85F * hit) * out, -0.15F * hit * out);
        event.getPoseStack().mulPose(Axis.XP.rotationDegrees((15F * raise - 45F * hit) * out));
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
        boolean pulled = self.getAbilities().flying && StormbreakerMod.isWeapon(self.getMainHandItem())
                && self.getDeltaMovement().lengthSqr() > 0.02 && !self.isUsingItem();
        pullOld = pull;
        pull = Mth.approach(pull, pulled ? 1F : 0F, 0.12F);
        while (ClientSetup.THROW_KEY.consumeClick()) {
            Network.CHANNEL.sendToServer(new Network.ThrowKey());
        }
        BifrostClient.tick();
        while (ClientSetup.STORM_KEY.consumeClick()) {
            Network.CHANNEL.sendToServer(new Network.StormKey());
        }
        while (ClientSetup.BIFROST_KEY.consumeClick()) {
            Network.CHANNEL.sendToServer(new Network.BifrostKey());
        }
        while (ClientSetup.POWER_KEY.consumeClick()) {
            Network.CHANNEL.sendToServer(new Network.PowerKey());
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.clear();
        BifrostClient.reset();
    }

    /**
     * Voo com a arma: a direção vem do mouse, W segue em frente e sem tecla o jogador paira.
     * Espaço sobe e Shift desce, como no voo normal.
     */
    @SubscribeEvent
    public static void input(MovementInputUpdateEvent event) {
        Player player = event.getEntity();
        Input input = event.getInput();
        if (BifrostClient.active()) { // sugado para cima pela luz
            player.setDeltaMovement(0, BifrostClient.lift(), 0);
            input.leftImpulse = 0;
            input.forwardImpulse = 0;
            input.jumping = false;
            input.shiftKeyDown = false;
            return;
        }
        long slam = ClientState.slamTime(player.getId());
        if (slam >= 0 && slam < 600) {
            if (slam > 300 && !player.onGround()) player.setDeltaMovement(0, -1.4, 0);
            else player.setDeltaMovement(0, Math.min(0, player.getDeltaMovement().y), 0);
            input.leftImpulse = 0;
            input.forwardImpulse = 0;
            input.jumping = false;
            return;
        }
        boolean weapon = StormbreakerMod.isWeapon(player.getMainHandItem())
                || StormbreakerMod.isWeapon(player.getOffhandItem());
        if (player.getAbilities().flying && weapon) {
            if (player.getPersistentData().getInt("mjolnirDash") <= 0) {
                double speed = Minecraft.getInstance().options.keySprint.isDown() ? 1.6 : 0.8;
                Vec3 move = input.up ? player.getLookAngle().scale(speed) : Vec3.ZERO;
                float yaw = player.getYRot() * Mth.DEG_TO_RAD;
                Vec3 ahead = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
                Vec3 right = new Vec3(-ahead.z, 0, ahead.x);
                double slow = speed * 0.6;
                if (input.down) move = move.subtract(ahead.scale(slow));
                if (input.right) move = move.add(right.scale(slow));
                if (input.left) move = move.subtract(right.scale(slow));
                player.setDeltaMovement(move);
            }
            input.leftImpulse = 0;
            input.forwardImpulse = 0;
        } else if (player.isUsingItem() && StormbreakerMod.isWeapon(player.getUseItem())) {
            input.leftImpulse *= 5F;   // o jogo multiplica por 0.2 ao usar item
            input.forwardImpulse *= 5F;
        }
    }

    private static boolean overCape(Screen screen, double mouseX, double mouseY) {
        if (CuriosCompat.loaded() || !(screen instanceof InventoryScreen inventory)) return false;
        double x = mouseX - inventory.getGuiLeft(), y = mouseY - inventory.getGuiTop();
        return x >= 76 && x < 94 && y >= 25 && y < 43;
    }

    /** Espaço da capa, ao lado do peitoral. */
    @SubscribeEvent
    public static void capeSlot(ContainerScreenEvent.Render.Foreground event) {
        Minecraft mc = Minecraft.getInstance();
        if (CuriosCompat.loaded() || !(event.getContainerScreen() instanceof InventoryScreen) || mc.player == null) return;
        GuiGraphics graphics = event.getGuiGraphics();
        graphics.fill(76, 25, 94, 43, 0xFF373737);
        graphics.fill(77, 26, 94, 43, 0xFFFFFFFF);
        graphics.fill(77, 26, 93, 42, 0xFF8B8B8B);
        if (ClientState.hasCape(mc.player.getId())) {
            graphics.renderItem(new ItemStack(StormbreakerMod.CAPE.get()), 77, 26);
        } else {
            graphics.drawString(mc.font, "C", 82, 30, 0xFF555555, false);
        }
        if (overCape(event.getContainerScreen(), event.getMouseX(), event.getMouseY())) {
            graphics.fill(77, 26, 93, 42, 0x60FFFFFF);
        }
    }

    @SubscribeEvent
    public static void capeTooltip(ScreenEvent.Render.Post event) {
        if (overCape(event.getScreen(), event.getMouseX(), event.getMouseY())) {
            event.getGuiGraphics().renderTooltip(Minecraft.getInstance().font,
                    Component.translatable("item.stormbreaker.cape"), event.getMouseX(), event.getMouseY());
        }
    }

    @SubscribeEvent
    public static void capePress(ScreenEvent.MouseButtonPressed.Pre event) {
        if (overCape(event.getScreen(), event.getMouseX(), event.getMouseY())) {
            Network.CHANNEL.sendToServer(new Network.CapeClick());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void capeRelease(ScreenEvent.MouseButtonReleased.Pre event) {
        if (overCape(event.getScreen(), event.getMouseX(), event.getMouseY())) event.setCanceled(true);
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
        effects(buffers, pose);
        pose.popPose();
        buffers.endBatch(RenderType.lightning());
    }

    /** Onda de choque, explosão no chão e raio do céu (tudo amarelo). */
    private static void effects(MultiBufferSource.BufferSource buffers, PoseStack pose) {
        long now = System.currentTimeMillis();
        ClientState.EFFECTS.removeIf(e -> now - e.start()
                > (e.type() == Network.BIFROST ? 36000 : e.type() == Network.BIFROST_ARRIVE ? 2500 : 600));
        if (ClientState.EFFECTS.isEmpty()) return;
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        for (ClientState.Effect effect : ClientState.EFFECTS) {
            float age = (now - effect.start()) / 600F;
            Vec3 at = effect.at();
            long seed = effect.start() + now / 60L * 131L;
            if (effect.type() == Network.BIFROST || effect.type() == Network.BIFROST_ARRIVE) {
                bifrost(out, pose.last().pose(), at, now);
            } else if (effect.type() == Network.SHOCKWAVE) {
                double radius = 0.5 + 5.5 * Math.min(1F, age * 1.5F);
                for (double height : new double[]{0.2, 1.0}) {
                    for (int i = 0; i < 24; i++) {
                        Bolt.draw(out, pose.last().pose(), ring(at, radius, i, 24, height),
                                ring(at, radius, i + 1, 24, height), 3, 0.35, 0.04F * (1F - age) + 0.01F,
                                seed + i, 1F, 0.78F, 0.02F);
                    }
                }
            } else if (effect.type() == Network.SLAM) {
                double radius = 5.0 * Math.min(1F, age * 2F);
                for (int i = 0; i < 14; i++) {
                    Vec3 end = ring(at, radius, i, 14, 0.15);
                    Bolt.draw(out, pose.last().pose(), at.add(0, 0.3, 0), end, 7, 0.7, 0.05F * (1F - age) + 0.01F,
                            seed + i, 1F, 0.78F, 0.02F);
                    Bolt.draw(out, pose.last().pose(), end, end.add(0, 2.0 * (1F - age), 0), 4, 0.4, 0.025F,
                            seed * 3 + i, 1F, 0.78F, 0.02F);
                }
            } else {
                for (int i = 0; i < 3; i++) {
                    Bolt.draw(out, pose.last().pose(), at.add(0, 40, 0), at, 24, 1.5 + i, i == 0 ? 0.12F : 0.04F,
                            seed + i * 977L, 1F, 0.78F, 0.02F);
                }
            }
        }
    }

    /** Coluna de luz com as cores do arco-íris, girando até o céu. */
    private static void bifrost(VertexConsumer out, Matrix4f matrix, Vec3 at, long now) {
        float spin = (now % 4000L) / 4000F;
        int sides = 14;
        for (double[] layer : new double[][]{{1.0, 0.22}, {1.5, 0.09}}) {
            for (int i = 0; i < sides; i++) {
                float hue = (i / (float) sides + spin) % 1F;
                int rgb = Mth.hsvToRgb(hue, 0.85F, 1F);
                float r = (rgb >> 16 & 255) / 255F, g = (rgb >> 8 & 255) / 255F, b = (rgb & 255) / 255F;
                Vec3 a = ring(at, layer[0], i, sides, -0.2), c = ring(at, layer[0], i + 1, sides, -0.2);
                Vec3[] quad = {a, c, c.add(0, 250, 0), a.add(0, 250, 0)};
                for (int k = 0; k < 8; k++) { // as duas faces
                    Vec3 v = quad[k < 4 ? k : 7 - k];
                    out.vertex(matrix, (float) v.x, (float) v.y, (float) v.z).color(r, g, b, (float) layer[1]).endVertex();
                }
            }
        }
        for (int i = 0; i < 3; i++) {
            int rgb = Mth.hsvToRgb((spin * 3F + i / 3F) % 1F, 0.7F, 1F);
            Bolt.draw(out, matrix, at, at.add(0, 40, 0), 30, 1.8, 0.03F, now / 70L + i * 53L,
                    (rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F);
        }
    }

    private static Vec3 ring(Vec3 center, double radius, int i, int total, double height) {
        double angle = Math.PI * 2 * i / total;
        return center.add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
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
