package com.tosak.stormbreaker;

import net.minecraft.advancements.Advancement;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Digno = já curou um aldeão zumbi OU nunca matou um animal. Usa dados que o jogo já salva. */
public final class Worthiness {
    private Worthiness() {
    }

    public static boolean isWorthy(ServerPlayer player) {
        return player.isCreative() || curedVillager(player) || !killedAnimal(player);
    }

    private static boolean curedVillager(ServerPlayer player) {
        Advancement cure = player.server.getAdvancements()
                .getAdvancement(new ResourceLocation("minecraft", "story/cure_zombie_villager"));
        return cure != null && player.getAdvancements().getOrStartProgress(cure).isDone();
    }

    private static boolean killedAnimal(ServerPlayer player) {
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            MobCategory category = type.getCategory();
            if (category == MobCategory.MONSTER || category == MobCategory.MISC) continue;
            if (player.getStats().getValue(Stats.ENTITY_KILLED.get(type)) > 0) return true;
        }
        return false;
    }
}
