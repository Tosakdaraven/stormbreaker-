package com.tosak.stormbreaker;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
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
    static final String TIME = "mjolnirDash", FLIGHT = "mjolnirFlight";
    private static final String SPEED = "mjolnirDashSpeed", IMPACT_UNTIL = "mjolnirImpactUntil";

    private record Sweep(Vec3 last, Set<UUID> hit) {
    }

    private static final Map<ServerPlayer, Sweep> SWEEPS = new WeakHashMap<>();

    private Dash() {
    }

    public static void start(Player player, float speed) {
        CompoundTag data = player.getPersistentData();
        data.putInt(TIME, TICKS);
        data.putFloat(SPEED, speed);
        data.putBoolean(FLIGHT, true);
        data.putLong(IMPACT_UNTIL, player.level().getGameTime() + TICKS + 20);
        data.putInt("mjolnirIdle", 0);
        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;
        if (player.isLocalPlayer()) {
            player.onUpdateAbilities();
            player.setDeltaMovement(player.getLookAngle().scale(speed).add(0, player.onGround() ? 0.35 : 0, 0));
        } else if (player instanceof ServerPlayer server) {
            server.onUpdateAbilities();
            SWEEPS.put(server, new Sweep(player.position(), new HashSet<>()));
            player.level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_3,
                    SoundSource.PLAYERS, 1F, 0.8F);
        }
    }

    /** Impacto do impulso: fere quem está perto e abre uma cratera onde bateu. */
    static void impact(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        // só vale uma vez por impulso
        if (data.getLong(IMPACT_UNTIL) < player.level().getGameTime()) return;
        data.remove(IMPACT_UNTIL);
        data.putInt(TIME, 0);
        SWEEPS.remove(player);

        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(5.0), e -> e != player && e.isAlive())) {
            target.hurt(player.level().damageSources().playerAttack(player), DAMAGE);
            target.knockback(1.8, player.getX() - target.getX(), player.getZ() - target.getZ());
        }
        breakBlocks(player, player.position().add(0, player.getBbHeight() * 0.5, 0)
                .add(player.getLookAngle().scale(1.5)));
        player.serverLevel().sendParticles(ParticleTypes.EXPLOSION_EMITTER, player.getX(), player.getY() + 0.5,
                player.getZ(), 1, 0, 0, 0, 0);
        player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2F, 0.8F);
        Network.sendEffect(player, Network.SLAM, player.position());
    }

    /**
     * Quebra tudo em volta do ponto de impacto; só minérios dropam.
     * Poupa blocos inquebráveis (bedrock, altar) e os que guardam dados (baús, fornalhas).
     */
    private static void breakBlocks(ServerPlayer player, Vec3 center) {
        if (!player.mayBuild()) return;
        ServerLevel level = player.serverLevel();
        BlockPos middle = BlockPos.containing(center);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-3, -3, -3), middle.offset(3, 3, 3))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0
                    || pos.getCenter().distanceToSqr(center) > 2.5 * 2.5 || !level.mayInteract(player, pos)) continue;
            level.destroyBlock(pos.immutable(), state.is(Tags.Blocks.ORES), player);
        }
    }

    static void tick(Player player) {
        CompoundTag data = player.getPersistentData();
        int time = data.getInt(TIME);
        if (time <= 0) return;
        boolean stop = !StormbreakerMod.isWeapon(player.getMainHandItem())
                && !StormbreakerMod.isWeapon(player.getOffhandItem());
        if (player.isLocalPlayer()) {
            // bateu em parede, chão ou teto: o cliente avisa o servidor
            boolean impact = time < TICKS - 1 && (player.horizontalCollision
                    || player.onGround() && player.getXRot() > 35
                    || player.verticalCollision && player.getXRot() < -35);
            if (impact && !stop) {
                Network.CHANNEL.sendToServer(new Network.Impact());
                stop = true;
            }
            if (!stop) player.setDeltaMovement(player.getLookAngle().scale(data.getFloat(SPEED)));
            if (time == 1) {
                player.setDeltaMovement(player.getDeltaMovement().scale(0.35));
                if (!player.onGround() && player.getAbilities().mayfly) { // segue flutuando
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                }
            }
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
        if (stop && player instanceof ServerPlayer server) SWEEPS.remove(server);
    }
}
