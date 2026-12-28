package com.tosak.stormbreaker;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fml.ModList;

import java.util.Optional;

/** Suporte opcional ao Curios API. */
public final class CuriosCompat {
    private CuriosCompat() {
    }

    public static boolean loaded() {
        return ModList.get().isLoaded("curios");
    }

    public static boolean wearsCape(LivingEntity entity) {
        if (!loaded()) return false;
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            LazyOptional<?> inventory = (LazyOptional<?>) api.getMethod("getCuriosInventory", LivingEntity.class)
                    .invoke(null, entity);
            Object handler = inventory.resolve().orElse(null);
            if (handler == null) return false;
            Object found = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler")
                    .getMethod("findFirstCurio", Item.class).invoke(handler, StormbreakerMod.CAPE.get());
            return ((Optional<?>) found).isPresent();
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }
}
