package com.tosak.stormbreaker.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Desenha o modelo 3D e, em cima dele, os raios. */
public class AxeRenderer extends BlockEntityWithoutLevelRenderer {
    public static final ResourceLocation MODEL = StormbreakerMod.rl("item/stormbreaker_3d");

    public AxeRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getModelManager().getModel(MODEL);
        VertexConsumer solid = ItemRenderer.getFoilBufferDirect(buffers, Sheets.cutoutBlockSheet(), true, stack.hasFoil());
        mc.getItemRenderer().renderModelLists(model, stack, light, overlay, pose, solid);

        if (context == ItemDisplayContext.GUI || context == ItemDisplayContext.FIXED) return;
        AxeTip.capture(context, pose);

        VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
        long time = Util.getMillis() / 90L;
        RandomSource random = RandomSource.create(time * 31L);
        for (int i = 0; i < 4; i++) {
            Vec3 a = onHead(random);
            Vec3 b = i == 0 ? new Vec3(0.5, 0.25 + random.nextDouble() * 0.45, 0.5) : onHead(random);
            Bolt.draw(glow, pose.last().pose(), a, b, 5, 0.12, 0.0035F, time + i * 977L, 1F, 0.78F, 0.02F);
        }
    }

    /** Ponto aleatório na cabeça do machado (coordenadas do modelo). */
    private static Vec3 onHead(RandomSource random) {
        return new Vec3(0.28 + random.nextDouble() * 0.42, 0.74 + random.nextDouble() * 0.23,
                0.42 + random.nextDouble() * 0.16);
    }
}
