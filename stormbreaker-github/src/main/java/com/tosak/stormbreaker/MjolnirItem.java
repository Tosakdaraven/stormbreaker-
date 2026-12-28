package com.tosak.stormbreaker;

import com.tosak.stormbreaker.client.AxeRenderer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public class MjolnirItem extends SwordItem {
    private static final int MIN_CHARGE = 10;

    public MjolnirItem() {
        // 1 (jogador) + 4 (netherite) + 8 = 13 de dano
        super(Tiers.NETHERITE, 8, -2.5F, new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!level.isClientSide && remaining % 4 == 0) {
            float charge = Math.min(1F, (getUseDuration(stack) - remaining) / 25F);
            level.playSound(null, user.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS,
                    0.6F, 0.7F + charge);
        }
    }

    /** Ao soltar o botão, o martelo arranca o jogador. Roda no cliente e no servidor. */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        int charged = getUseDuration(stack) - remaining;
        if (charged < MIN_CHARGE || !(user instanceof Player player)) return;
        Dash.start(player, 1.6F + 1.4F * Math.min(1F, charged / 30F));
    }

    @Override
    public boolean canBeHurtBy(DamageSource source) {
        return false; // o martelo caído não é destruído por lava, explosão ou cacto
    }

    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        Level level = entity.level();
        if (!level.isClientSide) {
            if (entity.getY() < level.getMinBuildHeight()) {
                entity.teleportTo(entity.getX(), level.getMinBuildHeight() + 80, entity.getZ());
                entity.setNoGravity(true);
                entity.setDeltaMovement(0, 0, 0);
            }
            if (entity.tickCount % 40 == 0) MjolnirData.remember(level, entity.blockPosition());
        }
        return false;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private AxeRenderer renderer;

            @Override
            public AxeRenderer getCustomRenderer() {
                if (renderer == null) renderer = new AxeRenderer();
                return renderer;
            }
        });
    }
}
