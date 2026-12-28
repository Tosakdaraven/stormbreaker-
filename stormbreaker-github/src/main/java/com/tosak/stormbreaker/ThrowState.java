package com.tosak.stormbreaker;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * Enquanto o machado voa, o item fica guardado nos dados do jogador e a entidade é só o "corpo".
 * Assim ele não se perde nem duplica se o chunk descarregar, o jogador sair ou o servidor fechar.
 */
public final class ThrowState {
    private static final String KEY = "stormbreakerThrown";

    private ThrowState() {
    }

    private static CompoundTag persisted(Player player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG)) data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static boolean isThrown(Player player) {
        return persisted(player).contains(KEY);
    }

    /** Esquece o arremesso sem devolver o item (outra pessoa pegou ou ele caiu). */
    public static void release(Player player) {
        persisted(player).remove(KEY);
    }

    /** A arma que está voando (vazio se nenhuma). */
    public static ItemStack thrownWeapon(Player player) {
        return isThrown(player) ? ItemStack.of(persisted(player).getCompound(KEY).getCompound("item")) : ItemStack.EMPTY;
    }

    public static boolean isCurrent(Player player, UUID entity) {
        return isThrown(player) && persisted(player).getCompound(KEY).getUUID("entity").equals(entity);
    }

    private static ThrownStormbreaker find(ServerPlayer player) {
        if (!isThrown(player)) return null;
        Entity entity = player.serverLevel().getEntity(persisted(player).getCompound(KEY).getUUID("entity"));
        return entity instanceof ThrownStormbreaker axe && !axe.isRemoved() ? axe : null;
    }

    /** Tecla G: lança ou chama de volta. */
    public static void toggle(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        if (isThrown(player)) {
            ThrownStormbreaker axe = find(player);
            if (axe != null) axe.recall();
            else giveBack(player);
            return;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!StormbreakerMod.isWeapon(stack)) continue;
            ThrownStormbreaker axe = StormbreakerMod.THROWN.get().create(player.serverLevel());
            if (axe == null) return;
            axe.launch(player, stack.copy());
            CompoundTag tag = new CompoundTag();
            tag.put("item", stack.copy().save(new CompoundTag()));
            tag.putUUID("entity", axe.getUUID());
            tag.putInt("slot", hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : -1);
            persisted(player).put(KEY, tag);
            player.stopUsingItem();
            player.setItemInHand(hand, ItemStack.EMPTY);
            player.serverLevel().addFreshEntity(axe);
            player.level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1F, 0.8F);
            return;
        }
    }

    /** Se a entidade sumiu (chunk, portal, relog), devolve o item sozinho. */
    public static void recoverIfLost(ServerPlayer player) {
        if (player.isAlive() && isThrown(player) && find(player) == null) giveBack(player);
    }

    public static void giveBack(ServerPlayer player) {
        if (!isThrown(player)) return;
        CompoundTag tag = persisted(player).getCompound(KEY);
        ItemStack stack = ItemStack.of(tag.getCompound("item"));
        int slot = tag.getInt("slot");
        persisted(player).remove(KEY);
        if (slot == -1 && player.getOffhandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.OFF_HAND, stack);
        } else if (slot >= 0 && player.getInventory().getItem(slot).isEmpty()) {
            player.getInventory().setItem(slot, stack);
        } else if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1F, 1F);
    }
}
