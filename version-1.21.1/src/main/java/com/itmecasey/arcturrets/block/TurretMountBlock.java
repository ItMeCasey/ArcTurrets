package com.itmecasey.arcturrets.block;

import com.itmecasey.arcturrets.Menus;
import com.itmecasey.arcturrets.ModContent;
import com.itmecasey.arcturrets.item.BarrelHeadItem;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Modular Arc Turret mount — can be placed on floor, wall, or ceiling. */
public class TurretMountBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

    private static final VoxelShape FLOOR = Block.box(2, 0, 2, 14, 12, 14);
    private static final VoxelShape CEILING = Block.box(2, 4, 2, 14, 16, 14);
    private static final VoxelShape NORTH = Block.box(2, 2, 4, 14, 14, 16);
    private static final VoxelShape SOUTH = Block.box(2, 2, 0, 14, 14, 12);
    private static final VoxelShape WEST = Block.box(4, 2, 2, 16, 14, 14);
    private static final VoxelShape EAST = Block.box(0, 2, 2, 12, 14, 14);

    public TurretMountBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
    }

    // Kept without @Override so common/ compiles on both 26.1.2/26.2 (abstract) and 26.3/26.4 (removed).
    protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() {
        return com.mojang.serialization.MapCodec.unit(() -> this);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case UP -> FLOOR;
            case DOWN -> CEILING;
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TurretMountBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return createTickerHelper(type, ModContent.TURRET_ENTITY, TurretMountBlockEntity::clientTick);
        }
        return createTickerHelper(type, ModContent.TURRET_ENTITY, TurretMountBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof TurretMountBlockEntity turret)) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            // Safe sneak-empty-hand pickup preserving energy, barrel, chips, and settings
            ItemStack drop = turret.toItemStack();
            turret.clearForPickup();
            level.removeBlock(pos, false);
            if (!player.getInventory().add(drop)) {
                player.spawnAtLocation(drop);
            }
            level.playSound(null, pos, ModContent.TURRET_SWAP, SoundSource.BLOCKS, 0.7F, 0.9F);
            return InteractionResult.CONSUME;
        }
        if (player instanceof ServerPlayer serverPlayer && Menus.TURRET != null) {
            Menus.TURRET.open(serverPlayer, getName(), pos,
                    (id, inv, opener) -> turret.createMenu(id, inv));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                                  Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown() && stack.getItem() instanceof BarrelHeadItem) {
            if (level.isClientSide()) {
                return net.minecraft.world.ItemInteractionResult.SUCCESS;
            }
            if (level.getBlockEntity(pos) instanceof TurretMountBlockEntity turret) {
                ItemStack previous = turret.swapBarrel(stack.copyWithCount(1));
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (!previous.isEmpty()) {
                    if (!player.getInventory().add(previous)) {
                        player.spawnAtLocation(previous);
                    }
                }
                level.playSound(null, pos, ModContent.TURRET_SWAP, SoundSource.BLOCKS, 0.8F, 1.05F);
                return net.minecraft.world.ItemInteractionResult.CONSUME;
            }
        }
        // Prevent sneak-right-clicking with arbitrary non-empty items from triggering empty-hand pickup
        if (player.isShiftKeyDown() && !stack.isEmpty()) {
            return net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof TurretMountBlockEntity turret) {
            turret.loadFromItemStack(stack);
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        BlockEntity be = builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (be instanceof TurretMountBlockEntity turret) {
            return List.of(turret.toItemStack());
        }
        return List.of(new ItemStack(this));
    }
}
