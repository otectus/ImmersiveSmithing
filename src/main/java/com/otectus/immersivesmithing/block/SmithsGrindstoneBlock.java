package com.otectus.immersivesmithing.block;

import com.mojang.serialization.MapCodec;
import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
import com.otectus.immersivesmithing.blockentity.SmithsGrindstoneBlockEntity;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.registry.ModBlockEntities;
import com.otectus.immersivesmithing.util.Feedback;
import com.otectus.immersivesmithing.work.GrindstoneActions;
import com.otectus.immersivesmithing.work.WorkLeases;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Optional post-crafting refinement for XP, as physical work: rest a finished piece at the wheel, choose an aspect and
 * hold the edge to the turning wheel for a pass ({@link GrindstoneActions}). Since 1.3.0 the block has a block entity for
 * the resting piece and the pass; the registry id, facing and shape are unchanged, and grindstones in older worlds gain
 * their block entity the first time they are used. Scores are capped at 100 and Faulty items cannot be refined.
 */
public class SmithsGrindstoneBlock extends BaseEntityBlock {
    public static final MapCodec<SmithsGrindstoneBlock> CODEC = simpleCodec(SmithsGrindstoneBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Base plank, two uprights, the wheel and its axle (1.2 geometry). */
    private static final StationShape SHAPE = new StationShape(Shapes.or(
            Block.box(1, 0, 3, 15, 2, 13),
            Block.box(2, 2, 6, 4, 11, 10),
            Block.box(12, 2, 6, 14, 11, 10),
            Block.box(5, 5, 6, 11, 6, 10),
            Block.box(5, 6, 4, 11, 8, 12),
            Block.box(5, 8, 3, 11, 12, 13),
            Block.box(5, 12, 4, 11, 14, 12),
            Block.box(5, 14, 6, 11, 15, 10),
            Block.box(0, 9, 7, 16, 11, 9)));

    public SmithsGrindstoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE.facing(state.getValue(FACING));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SmithsGrindstoneBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? createTickerHelper(type, ModBlockEntities.SMITHS_GRINDSTONE.get(), SmithsGrindstoneBlockEntity::clientTick)
                : createTickerHelper(type, ModBlockEntities.SMITHS_GRINDSTONE.get(), SmithsGrindstoneBlockEntity::serverTick);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof SmithsGrindstoneBlockEntity stone) {
            WorkLeases.onStationGone(level, pos);
            stone.dropContents();
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player.isSecondaryUseActive() && held.getItem() instanceof BlockItem) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (held.getItem() instanceof com.otectus.immersivesmithing.item.SmithingGuideItem) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof SmithsGrindstoneBlockEntity stone) {
            if (WorkLeases.heldByOther(level, pos, sp.getUUID())) Feedback.fail(sp, "station_in_use");
            else GrindstoneActions.use(sp, stone, hand, held);
        }
        return ItemInteractionResult.CONSUME;
    }

    /** What {@code smith} pays for one refinement of {@code piece}: {@link #levelCost(int)} through the registered cost modifiers. */
    public static int levelCost(ServerPlayer smith, ItemStack piece, int score) {
        return ImmersiveSmithingAPI.refinementLevelCost(smith, piece, levelCost(score));
    }

    /** XP levels for one refinement: the base cost plus one level per configured band of the current score. */
    public static int levelCost(int score) {
        return ServerConfig.get(ServerConfig.GRINDSTONE_BASE_LEVEL_COST) + score / ServerConfig.get(ServerConfig.GRINDSTONE_SCORE_PER_EXTRA_LEVEL);
    }
}
