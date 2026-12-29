package com.tosak.stormbreaker;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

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
        if (!(entity instanceof ThrownStormbreaker axe) || axe.isRemoved()) return null;
        if (player.serverLevel().isPositionEntityTicking(axe.blockPosition())) return axe;
        axe.discard(); // congelada numa área não simulada
        return null;
    }

    /** Tecla G: lança ou chama de volta. */
    public static void toggle(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        if (isThrown(player)) {
            ThrownStormbreaker axe = find(player);
            if (axe != null) axe.recall();
            else respawn(player, false);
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

    /** Guarda onde a arma está, para poder recriá-la no mesmo lugar. */
    static void track(ServerPlayer player, ThrownStormbreaker axe) {
        CompoundTag tag = persisted(player).getCompound(KEY);
        tag.putDouble("x", axe.getX());
        tag.putDouble("y", axe.getY());
        tag.putDouble("z", axe.getZ());
        tag.putString("dim", axe.level().dimension().location().toString());
        tag.putBoolean("resting", axe.isStuck());
    }

    /**
     * Se a entidade sumiu (chunk descarregado, portal, relog), o item NÃO volta sozinho para o
     * inventário: a arma parada reaparece onde estava, e a que voava continua voltando.
     */
    public static void recoverIfLost(ServerPlayer player) {
        if (player.tickCount % 10 != 0 || !player.isAlive() || !isThrown(player) || find(player) != null) return;
        respawn(player, persisted(player).getCompound(KEY).getBoolean("resting"));
    }

    private static void respawn(ServerPlayer player, boolean resting) {
        CompoundTag tag = persisted(player).getCompound(KEY);
        ServerLevel level = player.serverLevel();
        boolean here = tag.contains("x") && tag.getString("dim").equals(level.dimension().location().toString());
        Vec3 at = here ? new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"))
                : player.position().add(0, 30, 0); // outra dimensão: desce do céu
        if (resting) {
            // espera o dono chegar perto (ou apertar G)
            if (!here || !level.isPositionEntityTicking(BlockPos.containing(at))) return;
        } else if (at.distanceToSqr(player.position()) > 48 * 48) {
            at = player.position().add(at.subtract(player.position()).normalize().scale(48));
        }
        ThrownStormbreaker axe = StormbreakerMod.THROWN.get().create(level);
        if (axe == null) return;
        axe.restore(player, ItemStack.of(tag.getCompound("item")), at, resting);
        tag.putUUID("entity", axe.getUUID());
        level.addFreshEntity(axe);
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
