package com.tosak.stormbreaker;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.UUID;

public class ServerEvents {
    private static final UUID HEALTH_ID = UUID.fromString("6a1f6c0e-2d1b-4a8f-9a43-6f2a0b7c1d11");
    private static final UUID ARMOR_ID = UUID.fromString("b3d9a2f4-77c5-4e0a-8a3e-1c9d5e4f2a22");
    private static final String GRANTED = "stormbreakerFlight";
    static final String NO_FALL = "stormbreakerNoFall";

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            Dash.tick(event.player); // nos dois lados
            return;
        }
        if (!(event.player instanceof ServerPlayer player)) return;
        ThrowState.recoverIfLost(player);
        updateFlight(player);
        boolean weapon = hasAxe(player);
        // com o Curios, a capa do espaço antigo volta para o inventário
        ItemStack old = CapeSlot.stored(player);
        if (CuriosCompat.loaded() && !old.isEmpty() && player.getInventory().add(old.copy())) {
            CapeSlot.store(player, ItemStack.EMPTY);
        }
        boolean cape = !CapeSlot.stored(player).isEmpty() || hasStormbreaker(player) || CuriosCompat.wearsCape(player);
        Bifrost.tick(player);
        Storm.tick(player);
        modifier(player, Attributes.MAX_HEALTH, HEALTH_ID, "stormbreaker health", 12.0, weapon, true);
        modifier(player, Attributes.ARMOR, ARMOR_ID, "stormbreaker cape", 20.0, cape, false);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
        if (player.tickCount % 5 == 0) {
            Network.sendState(player, weapon, cape, player.getAbilities().flying);
        }
    }

    private static void modifier(ServerPlayer player, Attribute attribute, UUID id, String name, double value,
                                 boolean active, boolean permanent) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        boolean present = instance.getModifier(id) != null;
        if (active && !present) {
            AttributeModifier modifier = new AttributeModifier(id, name, value, AttributeModifier.Operation.ADDITION);
            if (permanent) instance.addPermanentModifier(modifier);
            else instance.addTransientModifier(modifier);
        } else if (!active && present) {
            instance.removeModifier(id);
        }
    }

    private static boolean hasStormbreaker(ServerPlayer player) {
        if (ThrowState.thrownWeapon(player).is(StormbreakerMod.AXE.get())) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(StormbreakerMod.AXE.get())) return true;
        }
        return false;
    }

    private static boolean holding(ServerPlayer player, Item item) {
        return player.getMainHandItem().is(item) || player.getOffhandItem().is(item);
    }

    /** O Stormbreaker voa com dois espaços; o Mjolnir só depois do impulso. */
    private static boolean canFly(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        boolean hammer = holding(player, StormbreakerMod.MJOLNIR.get());
        if (data.getBoolean(Dash.FLIGHT)) {
            boolean idle = data.getInt(Dash.TIME) <= 0 && (player.onGround() || !player.getAbilities().flying);
            int ticks = idle ? data.getInt("mjolnirIdle") + 1 : 0;
            data.putInt("mjolnirIdle", ticks);
            if (ticks > 10 || !hammer) data.remove(Dash.FLIGHT);
        }
        return Bifrost.active(player) || holding(player, StormbreakerMod.AXE.get()) || hammer && data.getBoolean(Dash.FLIGHT);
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
        if (canFly(player)) {
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                data.putBoolean(GRANTED, true);
                player.onUpdateAbilities();
            }
        } else if (data.getBoolean(GRANTED)) {
            data.remove(GRANTED);
            if (!player.isCreative() && !player.isSpectator()) {
                if (!player.onGround()) data.putBoolean(NO_FALL, true);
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
