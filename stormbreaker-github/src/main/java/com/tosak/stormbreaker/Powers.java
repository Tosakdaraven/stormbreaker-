package com.tosak.stormbreaker;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Tecla H. */
public final class Powers {
    private Powers() {
    }

    public static void use(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.is(StormbreakerMod.AXE.get())) {
                if (ready(player, "sbShockCooldown")) shockwave(player);
                return;
            }
            if (stack.is(StormbreakerMod.MJOLNIR.get())) {
                if (ready(player, "sbStrikeCooldown")) strike(player);
                return;
            }
        }
    }

    /** Tecla V: tempestade, com qualquer uma das armas. */
    public static void storm(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()
                || !StormbreakerMod.isWeapon(player.getMainHandItem())
                && !StormbreakerMod.isWeapon(player.getOffhandItem())
                || !ready(player, "sbStormCooldown")) return;
        cooldown(player, "sbStormCooldown", 200);
        Storm.start(player);
    }

    private static boolean ready(ServerPlayer player, String key) {
        long left = player.getPersistentData().getLong(key) - player.level().getGameTime();
        if (left <= 0 || left > 200) return true;
        player.displayClientMessage(Component.translatable("message.stormbreaker.cooldown", (left + 19) / 20), true);
        return false;
    }

    private static void cooldown(ServerPlayer player, String key, int ticks) {
        CompoundTag data = player.getPersistentData();
        data.putLong(key, player.level().getGameTime() + ticks);
    }

    private static void shockwave(ServerPlayer player) {
        cooldown(player, "sbShockCooldown", 60);
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(6.0), e -> e != player && e.isAlive() && e.distanceToSqr(player) <= 36)) {
            target.hurt(player.level().damageSources().playerAttack(player), 7.0F);
            target.knockback(1.2, player.getX() - target.getX(), player.getZ() - target.getZ());
        }
        Network.sendEffect(player, Network.SHOCKWAVE, player.position());
        player.level().playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1F, 0.7F);
    }

    private static void strike(ServerPlayer player) {
        HitResult hit = StormbreakerItem.trace(player, 1.0F, 64.0);
        if (!(hit instanceof EntityHitResult entity) || !(entity.getEntity() instanceof LivingEntity target)) {
            player.displayClientMessage(Component.translatable("message.stormbreaker.no_target"), true);
            return;
        }
        cooldown(player, "sbStrikeCooldown", 40);
        target.hurt(player.level().damageSources().playerAttack(player), 8.0F);
        Vec3 at = target.position();
        Network.sendEffect(player, Network.STRIKE, at);
        player.level().playSound(null, target.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 2F, 1F);
    }
}
