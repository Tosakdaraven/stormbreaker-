package com.tosak.stormbreaker;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraftforge.common.BasicItemListing;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Set;

public class CapeEvents {
    private static final Set<String> CHESTS = Set.of("simple_dungeon", "abandoned_mineshaft", "stronghold_corridor",
            "desert_pyramid", "jungle_temple", "end_city_treasure", "village/village_tannery", "woodland_mansion",
            "ancient_city", "ruined_portal");

    /** Coureiro: níveis 3 e 4, por 32 esmeraldas. */
    @SubscribeEvent
    public void trades(VillagerTradesEvent event) {
        if (event.getType() != VillagerProfession.LEATHERWORKER) return;
        for (int level : new int[]{3, 4}) {
            event.getTrades().get(level).add(new BasicItemListing(32, new ItemStack(StormbreakerMod.CAPE.get()), 1, 15));
        }
    }

    /** 10% de chance em alguns baús de estruturas. */
    @SubscribeEvent
    public void chests(LootTableLoadEvent event) {
        ResourceLocation name = event.getName();
        if (!name.getNamespace().equals("minecraft") || !name.getPath().startsWith("chests/")
                || !CHESTS.contains(name.getPath().substring(7))) return;
        event.getTable().addPool(LootPool.lootPool().name("stormbreaker_cape")
                .add(LootItem.lootTableItem(StormbreakerMod.CAPE.get()).setWeight(1))
                .add(EmptyLootItem.emptyItem().setWeight(9))
                .build());
    }

    @SubscribeEvent
    public void death(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        ItemStack cape = CapeSlot.stored(player);
        if (cape.isEmpty()) return;
        event.getDrops().add(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), cape));
        CapeSlot.store(player, ItemStack.EMPTY);
    }
}
