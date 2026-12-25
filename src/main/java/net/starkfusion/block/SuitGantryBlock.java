package net.starkfusion.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.starkfusion.client.GantryDisplay;
import net.starkfusion.logic.GantryArm;
import net.starkfusion.power.SuitUp;
import org.jspecify.annotations.Nullable;

/**
 * The assembly platform: nine parts of the same block, of which the middle one has the block entity. One item places them
 * all, away from the player like a bed, and when one part goes the others go too. The platform item comes from the loot of
 * the middle part only, and the suit from its block entity, so both drop once however it is broken.
 */
public class SuitGantryBlock extends BaseEntityBlock {
    public static final MapCodec<SuitGantryBlock> CODEC = simpleCodec(SuitGantryBlock::new);
    /** Numbered along x, then along z. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 8);
    /** Where the stored suit looks. */
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final int MIDDLE = 4;
    private static final VoxelShape SHAPE = Block.column(16.0, 0.0, GantryArm.PLATFORM_HEIGHT);

    public SuitGantryBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, MIDDLE).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, FACING);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    /** Where a part is, seen from the middle. */
    private static BlockPos offset(int part) {
        return new BlockPos(part % 3 - 1, 0, part / 3 - 1);
    }

    private static int part(int x, int z) {
        return x + 1 + (z + 1) * 3;
    }

    private static BlockPos middle(BlockPos pos, BlockState state) {
        return pos.subtract(offset(state.getValue(PART)));
    }

    private static boolean isPart(BlockState state, int part) {
        return state.getBlock() instanceof SuitGantryBlock && state.getValue(PART) == part;
    }

    /** The block entity of the platform this is a part of, or {@code null} when that is not here, or not loaded. */
    public static @Nullable SuitGantryBlockEntity controller(LevelReader level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof SuitGantryBlock)) {
            return null;
        }
        BlockPos middle = middle(pos, state);
        return level.hasChunkAt(middle) && level.getBlockEntity(middle) instanceof SuitGantryBlockEntity gantry ? gantry : null;
    }

    /** False when a part has disappeared without the others being told, as {@code /fill} does. */
    static boolean isWhole(Level level, BlockPos middle) {
        for (int part = 0; part <= 8; part++) {
            BlockPos pos = middle.offset(offset(part));
            if (level.hasChunkAt(pos) && !isPart(level.getBlockState(pos), part)) {
                return false;
            }
        }
        return true;
    }

    /** Puts all nine parts in the level, over whatever is there. */
    public static void place(Level level, BlockPos middle, Direction facing) {
        BlockState state = SFBlocks.SUIT_GANTRY.get().defaultBlockState().setValue(FACING, facing);
        for (int part = 0; part <= 8; part++) {
            BlockPos pos = middle.offset(offset(part));
            if (!level.getBlockState(pos).equals(state.setValue(PART, part))) {
                level.setBlock(pos, state.setValue(PART, part), Block.UPDATE_ALL);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ placing

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction ahead = context.getHorizontalDirection();
        BlockState state = defaultBlockState().setValue(FACING, ahead.getOpposite())
            .setValue(PART, part(-ahead.getStepX(), -ahead.getStepZ()));
        BlockPos middle = middle(context.getClickedPos(), state);
        Level level = context.getLevel();
        CollisionContext player = context.getPlayer() == null ? CollisionContext.empty() : CollisionContext.placementContext(context.getPlayer());
        for (int part = 0; part <= 8; part++) {
            BlockPos pos = middle.offset(offset(part));
            if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.getBlockState(pos).canBeReplaced(context)
                || !level.isUnobstructed(state, pos, player)) {
                if (context.getPlayer() instanceof ServerPlayer serverPlayer) {
                    serverPlayer.sendOverlayMessage(Component.translatable("block.stark_fusion.suit_gantry.no_room").withStyle(ChatFormatting.RED));
                }
                return null;
            }
        }
        return state;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (!level.isClientSide()) {
            place(level, middle(pos, state), state.getValue(FACING));
        }
    }

    // ------------------------------------------------------------------------------------------------ breaking

    /** An outer part takes the middle with it, which drops what the player should get for it. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos middle = middle(pos, state);
        if (!level.isClientSide() && !middle.equals(pos) && isPart(level.getBlockState(middle), MIDDLE)) {
            level.destroyBlock(middle, !player.preventsBlockDrops() && state.canHarvestBlock(level, pos, player), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Whatever removed this part: the rest follows. The middle drops the platform item, unless it is the one that went. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (level.restoringBlockSnapshots) {
            return; // A refused placement: the game takes the parts away itself, and nothing should drop.
        }
        BlockPos middle = middle(pos, state);
        if (state.getValue(PART) != MIDDLE) {
            if (isPart(level.getBlockState(middle), MIDDLE)) {
                level.destroyBlock(middle, true);
            }
            return;
        }
        for (int part = 0; part <= 8; part++) {
            BlockPos other = middle.offset(offset(part));
            if (part != MIDDLE && isPart(level.getBlockState(other), part)) {
                level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ the rest

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == MIDDLE ? new SuitGantryBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return createTickerHelper(type, SFBlocks.SUIT_GANTRY_ENTITY.get(), (l, pos, s, gantry) -> GantryDisplay.tick(gantry));
        }
        return createTickerHelper(type, SFBlocks.SUIT_GANTRY_ENTITY.get(),
            (l, pos, s, gantry) -> SuitGantryBlockEntity.serverTick((ServerLevel) l, pos, s, gantry));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hit) {
        // With a suit on, the click is for the platform, whatever is in the hand.
        if (SuitUp.markOf(stack) == null || SuitUp.wornMark(player) != null) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        SuitGantryBlockEntity gantry = level.isClientSide() ? null : controller(level, pos);
        if (gantry != null) {
            gantry.putIn(player, hand);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        SuitGantryBlockEntity gantry = level.isClientSide() ? null : controller(level, pos);
        if (gantry != null) {
            gantry.use(player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockPos turned = offset(state.getValue(PART)).rotate(rotation);
        return state.setValue(PART, part(turned.getX(), turned.getZ())).setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockPos from = offset(state.getValue(PART));
        int x = mirror == Mirror.FRONT_BACK ? -from.getX() : from.getX();
        int z = mirror == Mirror.LEFT_RIGHT ? -from.getZ() : from.getZ();
        return state.setValue(PART, part(x, z)).setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
