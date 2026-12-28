package com.tosak.stormbreaker;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** O martelo pousado no altar. Não quebra; só sai com quem for digno. */
public class MjolnirBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(3, 0, 4, 13, 16, 12);

    public MjolnirBlock() {
        super(BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).noOcclusion().noLootTable()
                .sound(SoundType.METAL).lightLevel(state -> 7));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        if (!Worthiness.isWorthy(server)) {
            player.displayClientMessage(Component.translatable("message.stormbreaker.unworthy"), true);
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.4F, 0.6F);
            return InteractionResult.CONSUME;
        }
        level.removeBlock(pos, false);
        ItemStack hammer = new ItemStack(StormbreakerMod.MJOLNIR.get());
        if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, hammer);
        else if (!player.getInventory().add(hammer)) player.drop(hammer, false);
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create((ServerLevel) level);
        if (bolt != null) {
            bolt.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        MjolnirData.taken(level, pos);
        return InteractionResult.CONSUME;
    }
}
