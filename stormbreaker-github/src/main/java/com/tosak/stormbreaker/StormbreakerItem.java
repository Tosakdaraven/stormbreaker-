package com.tosak.stormbreaker;

import com.tosak.stormbreaker.client.AxeRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public class StormbreakerItem extends SwordItem {
    public static final double BEAM_RANGE = 32.0;
    public static final float BEAM_DAMAGE = 6.0F;   // a cada meio segundo

    public StormbreakerItem() {
        // 1 (jogador) + 4 (netherite) + 5 = 10 de dano
        super(Tiers.NETHERITE, 5, -2.8F, new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false; // não quebra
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

    /** Onde o raio termina: entidade, bloco ou alcance máximo. Usado no servidor e no desenho do raio. */
    public static HitResult traceBeam(Player player, float partialTick) {
        return trace(player, partialTick, BEAM_RANGE);
    }

    public static HitResult trace(Player player, float partialTick, double range) {
        Level level = player.level();
        Vec3 from = player.getEyePosition(partialTick);
        Vec3 to = from.add(player.getViewVector(partialTick).scale(range));
        BlockHitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) to = block.getLocation();
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(level, player, from, to,
                new AABB(from, to).inflate(1.0), e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator());
        if (entity == null) return block.getType() != HitResult.Type.MISS ? block : BlockHitResult.miss(to, player.getDirection(), net.minecraft.core.BlockPos.containing(to));
        Entity target = entity.getEntity();
        return new EntityHitResult(target, target.position().add(0, target.getBbHeight() * 0.5, 0));
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server) || !(user instanceof Player player)) return;
        int elapsed = getUseDuration(stack) - remaining;
        HitResult hit = traceBeam(player, 1.0F);
        Vec3 at = hit.getLocation();
        if (elapsed % 2 == 0 && hit.getType() != HitResult.Type.MISS) {
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.3);
        }
        if (elapsed % 10 != 0) return;
        level.playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.5F, 1.6F);
        if (hit instanceof EntityHitResult entity) {
            entity.getEntity().hurt(level.damageSources().playerAttack(player), BEAM_DAMAGE);
        }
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
