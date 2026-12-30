package com.itmecasey.arcturrets.block;

import com.itmecasey.arcturrets.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Huge multi-block-sized autonomous or player-piloted Siege Cannon. */
public class SiegeCannonBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Block.box(-6, 0, -6, 22, 26, 22);

    public SiegeCannonBlock(Properties properties) {
        super(properties);
    }

    // Kept without @Override so common/ compiles on both 26.1.2/26.2 (abstract) and 26.3/26.4 (removed).
    protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() {
        return com.mojang.serialization.MapCodec.unit(() -> this);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SiegeCannonBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return createTickerHelper(type, ModContent.SIEGE_ENTITY, SiegeCannonBlockEntity::clientTick);
        }
        return createTickerHelper(type, ModContent.SIEGE_ENTITY, SiegeCannonBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof SiegeCannonBlockEntity cannon) {
            cannon.mountPlayer(player);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                                  Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown() && stack.getItem() instanceof com.itmecasey.arcdriller.item.UpgradeChipItem chip
                && "muffler".equals(chip.augment())) {
            if (level.isClientSide()) {
                return net.minecraft.world.ItemInteractionResult.SUCCESS;
            }
            if (level.getBlockEntity(pos) instanceof SiegeCannonBlockEntity cannon && cannon.installMuffler(player)) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                level.playSound(null, pos, ModContent.TURRET_SWAP, net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 1.0F);
                return net.minecraft.world.ItemInteractionResult.CONSUME;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }
}
