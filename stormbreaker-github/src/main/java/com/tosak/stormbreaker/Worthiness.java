package com.tosak.stormbreaker;

import net.minecraft.advancements.Advancement;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Digno = já curou um aldeão zumbi OU nunca matou um animal. Usa dados que o jogo já salva. */
public final class Worthiness {
    private static final String FALLEN = "mjolnirUnworthy";

    private Worthiness() {
    }

    public static boolean isWorthy(ServerPlayer player) {
        if (player.isCreative()) return true;
        if (persisted(player).getBoolean(FALLEN)) return false; // matou um animal carregando o martelo
        return curedVillager(player) || !killedAnimal(player);
    }

    /** Matar com o Mjolnir em posse tira a dignidade até curar um aldeão zumbi. */
    public static void setFallen(Player player, boolean fallen) {
        CompoundTag data = persisted(player);
        if (fallen) data.putBoolean(FALLEN, true);
        else data.remove(FALLEN);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
    }

    private static CompoundTag persisted(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static boolean isAnimal(EntityType<?> type) {
        return type.getCategory() != MobCategory.MONSTER && type.getCategory() != MobCategory.MISC;
    }

    private static boolean curedVillager(ServerPlayer player) {
        Advancement cure = player.server.getAdvancements()
                .getAdvancement(new ResourceLocation("minecraft", "story/cure_zombie_villager"));
        return cure != null && player.getAdvancements().getOrStartProgress(cure).isDone();
    }

    private static boolean killedAnimal(ServerPlayer player) {
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (!isAnimal(type)) continue;
            if (player.getStats().getValue(Stats.ENTITY_KILLED.get(type)) > 0) return true;
        }
        return false;
    }
}
