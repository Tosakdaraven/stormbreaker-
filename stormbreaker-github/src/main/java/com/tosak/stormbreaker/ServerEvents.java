package com.tosak.stormbreaker;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class ServerEvents {
    private static final String GRANTED = "stormbreakerFlight";
    private static final String NO_FALL = "stormbreakerNoFall";

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            Dash.tick(event.player); // nos dois lados
            return;
        }
        if (!(event.player instanceof ServerPlayer player)) return;
        ThrowState.recoverIfLost(player);
        updateFlight(player);
        if (player.tickCount % 5 == 0) {
            Network.sendState(player, hasAxe(player), player.getAbilities().flying);
        }
    }

    private static boolean holdsAxe(ServerPlayer player) {
        return StormbreakerMod.isWeapon(player.getMainHandItem())
                || StormbreakerMod.isWeapon(player.getOffhandItem());
    }

    private static boolean hasAxe(ServerPlayer player) {
        if (ThrowState.isThrown(player)) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (StormbreakerMod.isWeapon(stack)) return true;
        }
        return false;
    }

    private static void updateFlight(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        Abilities abilities = player.getAbilities();
        if (holdsAxe(player)) {
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                data.putBoolean(GRANTED, true);
                player.onUpdateAbilities();
            }
        } else if (data.getBoolean(GRANTED)) {
            data.remove(GRANTED);
            if (!player.isCreative() && !player.isSpectator()) {
                if (abilities.flying) data.putBoolean(NO_FALL, true);
                abilities.mayfly = false;
                abilities.flying = false;
                player.onUpdateAbilities();
            }
        }
        if (data.getBoolean(NO_FALL) && (player.onGround() || player.isInWater())) data.remove(NO_FALL);
    }

    /** Sem dano de queda se o machado saiu da mão no meio do voo (ex.: ao lançar). */
    @SubscribeEvent
    public void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getPersistentData().getBoolean(NO_FALL)) {
            player.getPersistentData().remove(NO_FALL);
            event.setCanceled(true);
        }
    }
}
