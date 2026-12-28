package com.tosak.stormbreaker;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.HashSet;
import java.util.WeakHashMap;

/** Bate a arma no chão e faz cair 30 trovões em volta, durante 4 segundos. */
public final class Storm {
    private static final int BOLTS = 30, SLAM_TICKS = 10, RAIN_TICKS = 80;
    private static final double RADIUS = 30.0;
    private static final float DAMAGE = 18.0F;

    private static final class State {
        int age, fallen;
        final Set<UUID> hit = new HashSet<>();
    }

    private static final Map<ServerPlayer, State> STORMS = new WeakHashMap<>();

    private Storm() {
    }

    static void start(ServerPlayer player) {
        STORMS.put(player, new State());
        player.stopUsingItem();
        player.getPersistentData().putBoolean(ServerEvents.NO_FALL, true);
        Network.sendSlam(player);
        player.level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 3F, 0.8F);
    }

    static void tick(ServerPlayer player) {
        State storm = STORMS.get(player);
        if (storm == null) return;
        if (!player.isAlive()) {
            STORMS.remove(player);
            return;
        }
        storm.age++;
        if (storm.age < SLAM_TICKS) return;
        if (storm.age == SLAM_TICKS) { // a arma bate no chão
            Network.sendEffect(player, Network.SLAM, player.position());
            player.serverLevel().sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 0.2,
                    player.getZ(), 6, 1.5, 0.1, 1.5, 0);
            player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.5F, 0.7F);
        }
        int due = Math.min(BOLTS, (storm.age - SLAM_TICKS + 1) * BOLTS / RAIN_TICKS + 1);
        while (storm.fallen < due) {
            bolt(player, storm);
            storm.fallen++;
        }
        if (storm.fallen >= BOLTS) STORMS.remove(player);
    }

    /** Animais, aldeões e outros pacíficos são poupados (matar animal tiraria a dignidade). */
    private static boolean isTarget(ServerPlayer player, LivingEntity e) {
        return e != player && e.isAlive() && (e instanceof Enemy || e instanceof Player other && player.canHarmPlayer(other));
    }

    private static void bolt(ServerPlayer player, State storm) {
        ServerLevel level = player.serverLevel();
        List<LivingEntity> targets = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(RADIUS, 16, RADIUS),
                e -> isTarget(player, e) && e.distanceToSqr(player) <= RADIUS * RADIUS && !storm.hit.contains(e.getUUID())));
        Vec3 at;
        if (!targets.isEmpty()) { // mira primeiro em quem ainda não foi atingido
            at = targets.get(level.random.nextInt(targets.size())).position();
        } else {
            double angle = level.random.nextDouble() * Math.PI * 2;
            double distance = 3 + Math.sqrt(level.random.nextDouble()) * (RADIUS - 3);
            at = ground(level, player.getX() + Math.cos(angle) * distance, player.getY(),
                    player.getZ() + Math.sin(angle) * distance);
        }
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(at, at).inflate(2.5, 4, 2.5), e -> isTarget(player, e))) {
            if (storm.hit.add(target.getUUID())) {
                target.hurt(level.damageSources().playerAttack(player), DAMAGE);
            }
        }
        Network.sendEffect(player, Network.STRIKE, at);
        level.playSound(null, BlockPos.containing(at), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS,
                1.2F, 0.7F + level.random.nextFloat() * 0.6F);
    }

    /** O chão mais próximo da altura do jogador (funciona em cavernas e no Nether). */
    private static Vec3 ground(ServerLevel level, double x, double y, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = 6; dy >= -12; dy--) {
            pos.set(x, y + dy, z);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                return new Vec3(x, pos.getY() + 1, z);
            }
        }
        return new Vec3(x, y, z);
    }
}
