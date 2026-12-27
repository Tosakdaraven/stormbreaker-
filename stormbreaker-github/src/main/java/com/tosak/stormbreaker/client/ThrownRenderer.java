package com.tosak.stormbreaker.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tosak.stormbreaker.StormbreakerMod;
import com.tosak.stormbreaker.ThrownStormbreaker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class ThrownRenderer extends EntityRenderer<ThrownStormbreaker> {
    public ThrownRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(ThrownStormbreaker axe, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, 0.4, 0);
        pose.mulPose(Axis.YP.rotationDegrees(Minecraft.getInstance().gameRenderer.getMainCamera().getYRot() * -1F + 90F));
        pose.mulPose(Axis.ZP.rotationDegrees(axe.isStuck() ? -135F : (axe.tickCount + partialTick) * -47F));
        pose.scale(1.6F, 1.6F, 1.6F);
        Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(StormbreakerMod.AXE.get()),
                ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, axe.level(), axe.getId());
        pose.popPose();
        super.render(axe, yaw, partialTick, pose, buffers, light);
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(ThrownStormbreaker axe) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
