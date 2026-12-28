package com.tosak.stormbreaker.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tosak.stormbreaker.StormbreakerMod;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Desenha o modelo 3D e, em cima dele, os raios. */
public class AxeRenderer extends BlockEntityWithoutLevelRenderer {
    public static final ResourceLocation MODEL = StormbreakerMod.rl("item/stormbreaker_3d");

    public static final ResourceLocation MJOLNIR_MODEL = StormbreakerMod.rl("item/mjolnir_3d");

    public AxeRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        boolean hammer = stack.is(StormbreakerMod.MJOLNIR.get());
        BakedModel model = mc.getModelManager().getModel(hammer ? MJOLNIR_MODEL : MODEL);
        boolean inHand = context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        Entity holder = context.firstPerson() ? mc.player
                : AxeTip.renderingPlayer >= 0 && mc.level != null ? mc.level.getEntity(AxeTip.renderingPlayer) : null;
        pose.pushPose();
        if (hammer && inHand && holder instanceof Player player && player.isUsingItem()
                && player.getUseItem().is(StormbreakerMod.MJOLNIR.get())) {
            // gira pelo cabo, na mão
            float t = player.getTicksUsingItem() + mc.getFrameTime();
            float degrees = t < 20F ? t * t * 1.5F : 600F + (t - 20F) * 60F;
            pose.translate(0.5, 0.17, 0.5);
            pose.mulPose(Axis.ZP.rotationDegrees(-degrees));
            pose.translate(-0.5, -0.17, -0.5);
        }
        VertexConsumer solid = ItemRenderer.getFoilBufferDirect(buffers, Sheets.cutoutBlockSheet(), true, stack.hasFoil());
        mc.getItemRenderer().renderModelLists(model, stack, light, overlay, pose, solid);

        if (context == ItemDisplayContext.GUI || context == ItemDisplayContext.FIXED) {
            pose.popPose();
            return;
        }
        if (!hammer) AxeTip.capture(context, pose);

        VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
        long time = Util.getMillis() / 90L;
        RandomSource random = RandomSource.create(time * 31L);
        for (int i = 0; i < 4; i++) {
            Vec3 a = hammer ? onHammer(random) : onHead(random);
            Vec3 b = i == 0 ? new Vec3(0.5, 0.25 + random.nextDouble() * 0.45, 0.5) : hammer ? onHammer(random) : onHead(random);
            Bolt.draw(glow, pose.last().pose(), a, b, 5, 0.12, 0.0035F, time + i * 977L, 1F, 0.78F, 0.02F);
        }
        pose.popPose();
    }

    /** Ponto aleatório na cabeça do machado (coordenadas do modelo). */
    private static Vec3 onHead(RandomSource random) {
        return new Vec3(0.28 + random.nextDouble() * 0.42, 0.74 + random.nextDouble() * 0.23,
                0.42 + random.nextDouble() * 0.16);
    }

    private static Vec3 onHammer(RandomSource random) {
        return new Vec3(0.3 + random.nextDouble() * 0.4, 0.48 + random.nextDouble() * 0.23,
                0.37 + random.nextDouble() * 0.26);
    }
}
