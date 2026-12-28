package com.tosak.stormbreaker;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(StormbreakerMod.ID)
public class StormbreakerMod {
    public static final String ID = "stormbreaker";

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);

    public static final RegistryObject<Item> AXE = ITEMS.register("stormbreaker", StormbreakerItem::new);

    public static final RegistryObject<Item> MJOLNIR = ITEMS.register("mjolnir", MjolnirItem::new);

    public static final RegistryObject<Item> CAPE = ITEMS.register("cape", CapeItem::new);

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    public static final RegistryObject<Block> MJOLNIR_ALTAR = BLOCKS.register("mjolnir", MjolnirBlock::new);

    public static boolean isWeapon(ItemStack stack) {
        return stack.is(AXE.get()) || stack.is(MJOLNIR.get());
    }

    public static final RegistryObject<EntityType<ThrownStormbreaker>> THROWN = ENTITIES.register("thrown_stormbreaker",
            () -> EntityType.Builder.<ThrownStormbreaker>of(ThrownStormbreaker::new, MobCategory.MISC)
                    .sized(0.8F, 0.8F).clientTrackingRange(12).updateInterval(1).noSave().fireImmune()
                    .build("thrown_stormbreaker"));

    public StormbreakerMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        ENTITIES.register(bus);
        BLOCKS.register(bus);
        bus.addListener(this::addToTab);
        Network.register();
        MinecraftForge.EVENT_BUS.register(new ServerEvents());
        MinecraftForge.EVENT_BUS.register(new MjolnirEvents());
        MinecraftForge.EVENT_BUS.register(new CapeEvents());
    }

    private void addToTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(AXE);
            event.accept(MJOLNIR);
            event.accept(CAPE);
        }
    }

    public static ResourceLocation rl(String path) {
        return new ResourceLocation(ID, path);
    }
}
