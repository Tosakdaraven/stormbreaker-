package com.tosak.stormbreaker;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;

/** Capa vermelha: vai no espaço próprio ao lado do peitoral e dá 20 de armadura. */
public class CapeItem extends Item {
    public CapeItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    }

    /** Botão direito com a capa na mão também equipa. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!CuriosCompat.loaded() && player instanceof ServerPlayer server && CapeSlot.stored(server).isEmpty()) {
            CapeSlot.store(server, held.copy());
            player.setItemInHand(hand, ItemStack.EMPTY);
            level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 1F, 1F);
            return InteractionResultHolder.consume(ItemStack.EMPTY);
        }
        return InteractionResultHolder.pass(held);
    }
}
