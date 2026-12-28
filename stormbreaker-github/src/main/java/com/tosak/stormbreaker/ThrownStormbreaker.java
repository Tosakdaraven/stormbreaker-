package com.tosak.stormbreaker;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class ThrownStormbreaker extends Entity {
    public static final float DAMAGE = 8.0F;
    private static final double SPEED = 2.2;
    private static final double MAX_DISTANCE = 128.0;
    private static final EntityDataAccessor<Boolean> STUCK =
            SynchedEntityData.defineId(ThrownStormbreaker.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<ItemStack> WEAPON =
            SynchedEntityData.defineId(ThrownStormbreaker.class, EntityDataSerializers.ITEM_STACK);

    private UUID owner;
    private Vec3 direction = Vec3.ZERO;
    private boolean returning;
    private double travelled;
    private double fallSpeed;
    private final Set<UUID> alreadyHit = new HashSet<>();

    private double lerpX, lerpY, lerpZ;
    private int lerpSteps;

    public ThrownStormbreaker(EntityType<? extends ThrownStormbreaker> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public ItemStack weapon() {
        return entityData.get(WEAPON);
    }

    public void launch(ServerPlayer player, ItemStack stack) {
        entityData.set(WEAPON, stack);
        owner = player.getUUID();
        direction = player.getLookAngle().normalize();
        setRot(player.getYRot(), 0);
        Vec3 start = player.getEyePosition().add(0, -0.4, 0);
        setPos(start.x, start.y, start.z);
    }

    public void recall() {
        if (returning) return;
        returning = true;
        alreadyHit.clear();
        entityData.set(STUCK, false);
    }

    public boolean isStuck() {
        return entityData.get(STUCK);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (lerpSteps > 0) {
                setPos(getX() + (lerpX - getX()) / lerpSteps, getY() + (lerpY - getY()) / lerpSteps,
                        getZ() + (lerpZ - getZ()) / lerpSteps);
                lerpSteps--;
            }
            if (!isStuck()) level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.4, getZ(), 0, 0, 0);
            return;
        }
        ServerLevel server = (ServerLevel) level();
        if (owner == null || !(server.getPlayerByUUID(owner) instanceof ServerPlayer player)
                || !ThrowState.isCurrent(player, getUUID())) {
            discard(); // o servidor devolve o machado ao dono (ver ThrowState)
            return;
        }
        if (distanceToSqr(player) > 160 * 160) recall();
        if (returning) {
            Vec3 delta = player.getEyePosition().add(0, -0.5, 0).subtract(position());
            if (delta.length() <= 2.2) {
                if (player.isAlive()) {
                    ThrowState.giveBack(player);
                    discard();
                }
                return;
            }
            move(player, position().add(delta.normalize().scale(2.0)));
        } else if (!isStuck()) {
            Vec3 next = position().add(direction.scale(SPEED));
            BlockHitResult block = level().clip(new ClipContext(position(), next,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            boolean blocked = block.getType() != HitResult.Type.MISS;
            if (blocked) next = block.getLocation().subtract(direction.scale(0.3));
            // fora da área que o servidor simula ele congelaria no ar, então volta
            if (!blocked && !server.isPositionEntityTicking(BlockPos.containing(next))) {
                recall();
                return;
            }
            move(player, next);
            travelled += SPEED;
            if (!blocked && travelled >= MAX_DISTANCE) recall();
            if (blocked) {
                entityData.set(STUCK, true);
                server.playSound(null, blockPosition(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1F, 0.8F);
            }
        }
        if (!returning && isStuck()) fall();
        if (tickCount % 6 == 0 && !isStuck()) {
            server.playSound(null, blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 0.3F, 1.6F);
        }
    }

    /** Gravidade: cai até ter um bloco embaixo, e volta a cair se o bloco for quebrado. */
    private void fall() {
        double speed = Math.min(fallSpeed + 0.06, 2.0);
        BlockHitResult ground = level().clip(new ClipContext(position().add(0, 0.05, 0),
                position().add(0, -speed, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (ground.getType() != HitResult.Type.MISS) {
            fallSpeed = 0;
            if (Math.abs(ground.getLocation().y - getY()) > 0.001) setPos(getX(), ground.getLocation().y, getZ());
        } else {
            fallSpeed = speed;
            setPos(getX(), getY() - speed, getZ());
            if (getY() < level().getMinBuildHeight() - 16) recall();
        }
    }

    private void move(ServerPlayer player, Vec3 next) {
        Vec3 from = position();
        AABB path = new AABB(from, next).inflate(1.0);
        for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, path,
                e -> e != player && e.isAlive())) {
            AABB box = target.getBoundingBox().inflate(0.6);
            if ((box.contains(from) || box.clip(from, next).isPresent()) && alreadyHit.add(target.getUUID())) {
                target.hurt(level().damageSources().playerAttack(player),
                        weapon().is(StormbreakerMod.MJOLNIR.get()) ? 9.0F : DAMAGE);
            }
        }
        setPos(next.x, next.y, next.z);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpSteps = 2;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(STUCK, false);
        entityData.define(WEAPON, ItemStack.EMPTY);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
