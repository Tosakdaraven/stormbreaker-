package com.tosak.stormbreaker.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.tosak.stormbreaker.StormbreakerMod;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = StormbreakerMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    public static final KeyMapping THROW_KEY = new KeyMapping("key.stormbreaker.throw",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.stormbreaker");

    public static final KeyMapping POWER_KEY = new KeyMapping("key.stormbreaker.power",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.stormbreaker");

    public static final KeyMapping BIFROST_KEY = new KeyMapping("key.stormbreaker.bifrost",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.stormbreaker");

    public static final KeyMapping STORM_KEY = new KeyMapping("key.stormbreaker.storm",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.stormbreaker");

    private ClientSetup() {
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> PlayerAnimationFactory.ANIMATION_DATA_FACTORY
                .registerFactory(StormbreakerMod.rl("thor"), 1000, ThorPose::new));
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(THROW_KEY);
        event.register(POWER_KEY);
        event.register(BIFROST_KEY);
        event.register(STORM_KEY);
    }

    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional event) {
        event.register(AxeRenderer.MODEL);
        event.register(AxeRenderer.MJOLNIR_MODEL);
    }

    @SubscribeEvent
    public static void renderTypes(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemBlockRenderTypes.setRenderLayer(StormbreakerMod.MJOLNIR_ALTAR.get(), RenderType.cutout()));
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(StormbreakerMod.THROWN.get(), ThrownRenderer::new);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            PlayerRenderer renderer = event.getSkin(skin);
            if (renderer != null) renderer.addLayer(new ThorLayer(renderer));
        }
    }
}
