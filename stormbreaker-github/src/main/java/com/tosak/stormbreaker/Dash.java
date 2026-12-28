package com.tosak.stormbreaker;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** Impulso do Mjolnir: o cliente move o jogador, o servidor aplica o dano. */
public final class Dash {
    public static final float DAMAGE = 20.0F;
    private static final int TICKS = 30;
    private static final String TIME = "mjolnirDash", SPEED = "mjolnirDashSpeed";

    private record Sweep(Vec3 last, Set<UUID> hit) {
    }

    private static final Map<ServerPlayer, Sweep> SWEEPS = new WeakHashMap<>();

    private Dash() {
    }

    public static void start(Player player, float speed) {
        CompoundTag data = player.getPersistentData();
        data.putInt(TIME, TICKS);
        data.putFloat(SPEED, speed);
        if (player.getAbilities().mayfly) player.getAbilities().flying = true;
        if (player.isLocalPlayer()) {
            player.onUpdateAbilities();
            player.setDeltaMovement(player.getLookAngle().scale(speed).add(0, player.onGround() ? 0.35 : 0, 0));
        } else if (player instanceof ServerPlayer server) {
            SWEEPS.put(server, new Sweep(player.position(), new HashSet<>()));
            player.level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_3,
                    SoundSource.PLAYERS, 1F, 0.8F);
        }
    }

    static void tick(Player player) {
        CompoundTag data = player.getPersistentData();
        int time = data.getInt(TIME);
        if (time <= 0) return;
        boolean stop = !StormbreakerMod.isWeapon(player.getMainHandItem())
                && !StormbreakerMod.isWeapon(player.getOffhandItem());
        if (player.isLocalPlayer()) {
            if (player.horizontalCollision && time < TICKS - 3) stop = true;
            if (!stop) player.setDeltaMovement(player.getLookAngle().scale(data.getFloat(SPEED)));
            if (time == 1) player.setDeltaMovement(player.getDeltaMovement().scale(0.35));
        } else if (player instanceof ServerPlayer server) {
            Sweep sweep = SWEEPS.get(server);
            if (sweep != null) {
                Vec3 now = player.position();
                AABB area = player.getBoundingBox().minmax(player.getBoundingBox().move(sweep.last().subtract(now)))
                        .inflate(1.5);
                for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, area,
                        e -> e != player && e.isAlive())) {
                    if (sweep.hit().add(target.getUUID())) {
                        target.hurt(player.level().damageSources().playerAttack(player), DAMAGE);
                        target.knockback(1.5, player.getX() - target.getX(), player.getZ() - target.getZ());
                    }
                }
                SWEEPS.put(server, new Sweep(now, sweep.hit()));
            }
        }
        data.putInt(TIME, stop ? 0 : time - 1);
    }
}
