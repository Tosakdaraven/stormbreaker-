package com.tosak.stormbreaker;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;

/** Onde está o martelo deste mundo. */
public class MjolnirData extends SavedData {
    public int x, y, z;
    public boolean chosen, placed, taken;
    public String dimension = "minecraft:overworld";

    public static MjolnirData get(ServerLevel any) {
        ServerLevel overworld = any.getServer().overworld();
        MjolnirData data = overworld.getDataStorage().computeIfAbsent(MjolnirData::load, MjolnirData::new,
                "stormbreaker_mjolnir");
        if (!data.chosen) data.choose(overworld);
        return data;
    }

    /** Sorteia um lugar entre 500 e 1200 blocos do ponto inicial do mundo. */
    public void choose(ServerLevel overworld) {
        double angle = overworld.random.nextDouble() * Math.PI * 2;
        double distance = 500 + overworld.random.nextInt(700);
        BlockPos spawn = overworld.getSharedSpawnPos();
        x = spawn.getX() + (int) (Math.cos(angle) * distance);
        z = spawn.getZ() + (int) (Math.sin(angle) * distance);
        chosen = true;
        placed = false;
        taken = false;
        dimension = "minecraft:overworld";
        setDirty();
    }

    /** Monta o altar quando alguém chega perto (o terreno precisa estar carregado). */
    public void placeIfNear(ServerLevel overworld) {
        if (placed || !overworld.hasChunk(x >> 4, z >> 4)) return;
        y = overworld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                overworld.setBlockAndUpdate(new BlockPos(x + dx, y - 1, z + dz), Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
            }
        }
        overworld.setBlockAndUpdate(new BlockPos(x, y, z), StormbreakerMod.MJOLNIR_ALTAR.get().defaultBlockState());
        placed = true;
        setDirty();
    }

    public static void remember(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return;
        MjolnirData data = get(server);
        if (!data.taken) return; // o altar ainda está intacto (ex.: cópia do criativo)
        data.x = pos.getX();
        data.y = pos.getY();
        data.z = pos.getZ();
        data.dimension = level.dimension().location().toString();
        data.setDirty();
    }

    public static void taken(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return;
        MjolnirData data = get(server);
        data.taken = true;
        remember(level, pos);
    }

    private static MjolnirData load(CompoundTag tag) {
        MjolnirData data = new MjolnirData();
        data.x = tag.getInt("x");
        data.y = tag.getInt("y");
        data.z = tag.getInt("z");
        data.chosen = tag.getBoolean("chosen");
        data.placed = tag.getBoolean("placed");
        data.taken = tag.getBoolean("taken");
        data.dimension = tag.getString("dimension");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("x", x);
        tag.putInt("y", y);
        tag.putInt("z", z);
        tag.putBoolean("chosen", chosen);
        tag.putBoolean("placed", placed);
        tag.putBoolean("taken", taken);
        tag.putString("dimension", dimension);
        return tag;
    }
}
