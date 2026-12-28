package com.tosak.stormbreaker;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Ponte Bifrost: tecla J com uma das armas na mão. */
public final class Bifrost {
    private static final String UNTIL = "bifrostUntil", X = "bifrostX", Y = "bifrostY", Z = "bifrostZ";
    private static final int DURATION = 700;

    private Bifrost() {
    }

    static boolean active(ServerPlayer player) {
        return player.getPersistentData().getLong(UNTIL) > 0;
    }

    public static void start(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || active(player)
                || !StormbreakerMod.isWeapon(player.getMainHandItem())
                && !StormbreakerMod.isWeapon(player.getOffhandItem())) return;
        CompoundTag data = player.getPersistentData();
        data.putLong(UNTIL, player.level().getGameTime() + DURATION);
        data.putDouble(X, player.getX());
        data.putDouble(Y, player.getY());
        data.putDouble(Z, player.getZ());
        player.stopRiding();
        Network.sendEffect(player, Network.BIFROST, player.position());
        Network.openBifrost(player);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2F, 1.4F);
    }

    static void tick(ServerPlayer player) {
        long until = player.getPersistentData().getLong(UNTIL);
        if (until > 0 && (player.level().getGameTime() > until || until - player.level().getGameTime() > DURATION
                || !player.isAlive())) end(player);
    }

    private static void end(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        Network.sendEffect(player, Network.BIFROST_END, new Vec3(data.getDouble(X), data.getDouble(Y), data.getDouble(Z)));
        data.remove(UNTIL);
        data.putBoolean(ServerEvents.NO_FALL, true);
    }

    /** 0 = Overworld, 1 = Nether, 2 = The End, qualquer outro = cancelar. */
    public static void choose(ServerPlayer player, int destination) {
        if (!active(player) || !player.isAlive()) return;
        end(player);
        if (destination < 0 || destination > 2) return;
        MinecraftServer server = player.server;
        ServerLevel level = server.getLevel(destination == 0 ? Level.OVERWORLD : destination == 1 ? Level.NETHER : Level.END);
        if (level == null) return;
        BlockPos pos = destination == 0 ? home(player, level) : destination == 1 ? nether(player, level) : end(level);
        player.stopUsingItem();
        player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        Network.sendEffect(player, Network.BIFROST_ARRIVE, Vec3.atBottomCenterOf(pos));
        level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 2F, 1.4F);
    }

    /** Cama do jogador, ou o ponto inicial do mundo. */
    private static BlockPos home(ServerPlayer player, ServerLevel level) {
        BlockPos bed = player.getRespawnPosition();
        if (bed != null && player.getRespawnDimension() == Level.OVERWORLD) return bed.above();
        BlockPos spawn = level.getSharedSpawnPos();
        level.getChunk(spawn.getX() >> 4, spawn.getZ() >> 4);
        return new BlockPos(spawn.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                spawn.getX(), spawn.getZ()), spawn.getZ());
    }

    /** Lugar seguro perto das coordenadas equivalentes; se não houver, cria uma plataforma. */
    private static BlockPos nether(ServerPlayer player, ServerLevel level) {
        double scale = player.level().dimension() == Level.NETHER ? 1.0 : 0.125;
        BlockPos center = level.getWorldBorder().clampToBounds(player.getX() * scale, 70, player.getZ() * scale);
        for (int dx : new int[]{0, 6, -6, 12, -12}) {
            for (int dz : new int[]{0, 6, -6, 12, -12}) {
                for (int y = 100; y >= 32; y--) {
                    BlockPos pos = new BlockPos(center.getX() + dx, y, center.getZ() + dz);
                    BlockPos floor = pos.below();
                    if (level.getBlockState(floor).isSolidRender(level, floor) && level.isEmptyBlock(pos)
                            && level.isEmptyBlock(pos.above())) return pos;
                }
            }
        }
        BlockPos pos = new BlockPos(center.getX(), 70, center.getZ());
        platform(level, pos, 1);
        return pos;
    }

    private static BlockPos end(ServerLevel level) {
        BlockPos pos = new BlockPos(100, 49, 0); // mesmo lugar da plataforma do portal do End
        platform(level, pos, 2);
        return pos;
    }

    private static void platform(ServerLevel level, BlockPos center, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                level.setBlockAndUpdate(center.offset(dx, -1, dz), Blocks.OBSIDIAN.defaultBlockState());
                for (int dy = 0; dy < 3; dy++) {
                    level.setBlockAndUpdate(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }
}
