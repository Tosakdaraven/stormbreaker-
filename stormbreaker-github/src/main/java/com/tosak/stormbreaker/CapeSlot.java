package com.tosak.stormbreaker;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** O espaço extra da capa, guardado nos dados do jogador. */
public final class CapeSlot {
    private static final String KEY = "stormbreakerCape";

    private CapeSlot() {
    }

    private static CompoundTag persisted(Player player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG)) data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static ItemStack stored(Player player) {
        return persisted(player).contains(KEY) ? ItemStack.of(persisted(player).getCompound(KEY)) : ItemStack.EMPTY;
    }

    public static void store(Player player, ItemStack stack) {
        if (stack.isEmpty()) persisted(player).remove(KEY);
        else persisted(player).put(KEY, stack.save(new CompoundTag()));
    }

    /** Clique no espaço da capa, dentro do inventário. */
    public static void click(ServerPlayer player) {
        if (player.containerMenu != player.inventoryMenu || player.isSpectator()) return;
        ItemStack carried = player.containerMenu.getCarried();
        if (!carried.isEmpty() && !carried.is(StormbreakerMod.CAPE.get())) return;
        ItemStack old = stored(player);
        if (carried.isEmpty() && old.isEmpty()) return;
        store(player, carried.copy());
        player.containerMenu.setCarried(old);
        player.containerMenu.broadcastChanges();
    }
}
