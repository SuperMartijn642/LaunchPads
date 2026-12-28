package com.supermartijn642.launchpads.block;

import com.supermartijn642.core.block.BaseBlock;
import com.supermartijn642.core.block.BlockProperties;
import com.supermartijn642.core.block.EntityHoldingBlock;
import com.supermartijn642.launchpads.LaunchPadsComponents;
import com.supermartijn642.launchpads.LaunchPadsTags;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadData;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * The Launch Pad and the Advanced Launch Pad. Everything but waterlogging lives in the {@link LaunchPadBlockEntity}.
 */
public class LaunchPadBlock extends BaseBlock implements EntityHoldingBlock, SimpleWaterloggedBlock {

    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /**
     * The pad's colour and whether it's ready, mirrored from the block entity so the block model shows them.
     */
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final PadType type;
    private final VoxelShape shape;

    public LaunchPadBlock(PadType type){
        super(false, BlockProperties.create()
            .mapColor(MapColor.METAL)
            .destroyTime(3.5f)
            .explosionResistance(6)
            .requiresCorrectTool()
            .sound(BlockSoundSets.NETHERITE_BLOCK)
            .pushReaction(PushReaction.IMMOVEABLE)
            .noOcclusion()
            .isRedstoneConductor(false)
            .isSuffocating(false)
        );
        this.type = type;
        this.shape = Block.box(0, 0, 0, 16, type.height(), 16);
        this.registerDefaultState(this.defaultBlockState().setValue(WATERLOGGED, false).setValue(COLOR, NeonColor.DEFAULT).setValue(LIT, false));
    }

    public PadType getType(){
        return this.type;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(WATERLOGGED, COLOR, LIT);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context){
        PadData data = context.getItemInHand().get(LaunchPadsComponents.PAD_DATA);
        return this.defaultBlockState()
            .setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER))
            .setValue(COLOR, data == null ? NeonColor.DEFAULT : data.color());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random){
        if(state.getValue(WATERLOGGED))
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected FluidState getFluidState(BlockState state){
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource() : super.getFluidState(state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context){
        return this.shape;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type){
        return false;
    }

    @Override
    protected InteractionFeedback interact(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, Direction hitSide, Vec3 hitLocation){
        if(!(level.getBlockEntity(pos) instanceof LaunchPadBlockEntity entity))
            return InteractionFeedback.PASS;
        ItemStack stack = player.getItemInHand(hand);

        DyeColor color = dyeColor(stack);
        if(color != null){
            if(color == entity.getData().color())
                return InteractionFeedback.CONSUME;
            if(!level.isClientSide())
                entity.dye(color, player, stack);
            return InteractionFeedback.SUCCESS;
        }

        if(player.isShiftKeyDown()){
            if(hand != InteractionHand.MAIN_HAND || !stack.isEmpty())
                return InteractionFeedback.PASS;
            if(this.type.isAdvanced()){
                if(!level.isClientSide())
                    entity.switchToNextTarget(player);
            }else if(level.isClientSide())
                LaunchPadBlockEntity.showTarget(entity, player);
            return InteractionFeedback.SUCCESS;
        }

        if(!level.isClientSide())
            entity.openScreen(player);
        return InteractionFeedback.SUCCESS;
    }

    /**
     * The colour of a dye item, or {@code null} when the item isn't a dye.
     */
    public static @Nullable DyeColor dyeColor(ItemStack stack){
        if(stack.isEmpty() || !stack.is(LaunchPadsTags.DYES))
            return null;
        DyeColor color = stack.get(DataComponents.DYE);
        if(color != null)
            return color;
        for(DyeColor value : DyeColor.values()){
            if(stack.is(LaunchPadsTags.dyes(value)))
                return value;
        }
        return null;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston){
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if(!level.isClientSide() && level.getBlockEntity(pos) instanceof LaunchPadBlockEntity entity)
            entity.onSignal(level.getBestNeighborSignal(pos));
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int b0, int b1){
        super.triggerEvent(state, level, pos, b0, b1);
        BlockEntity entity = level.getBlockEntity(pos);
        return entity != null && entity.triggerEvent(b0, b1);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state){
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction){
        return level.getBlockEntity(pos) instanceof LaunchPadBlockEntity entity && entity.isReady() ? 15 : 0;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston){
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        level.updateNeighbourForOutputSignal(pos, state.getBlock());
    }

    @Override
    public void appendItemInformation(ItemStack stack, Consumer<Component> info, boolean advanced){
        PadData data = stack.getOrDefault(LaunchPadsComponents.PAD_DATA, PadData.defaultFor(this.type)).normalized(this.type);
        info.accept(Component.translatable(this.type.isAdvanced() ? "launchpads.tooltip.info.advanced" : "launchpads.tooltip.info").withStyle(ChatFormatting.GRAY));
        info.accept(Component.translatable("launchpads.tooltip.range", gold(this.type.range())).withStyle(ChatFormatting.GRAY));
        if(this.type.isAdvanced())
            info.accept(Component.translatable("launchpads.tooltip.targets", gold(data.filledTargets()), gold(this.type.targets())).withStyle(ChatFormatting.GRAY));
        for(int i = 0; i < this.type.targets(); i++){
            TargetSlot slot = data.target(i);
            if(slot.pos().isEmpty())
                continue;
            BlockPos pos = slot.pos().get().pos();
            Component coordinates = gold(Component.translatable("launchpads.coordinates", pos.getX(), pos.getY(), pos.getZ()));
            if(this.type.isAdvanced())
                info.accept(Component.translatable("launchpads.tooltip.targets.entry", gold(i + 1), slot.displayName(), coordinates).withStyle(ChatFormatting.GRAY));
            else
                info.accept(Component.translatable("launchpads.tooltip.target", slot.displayName(), coordinates).withStyle(ChatFormatting.GRAY));
        }
        if(data.color() != NeonColor.DEFAULT)
            info.accept(Component.translatable("launchpads.tooltip.color", gold(colorName(data.color()))).withStyle(ChatFormatting.GRAY));
    }

    public static Component gold(int number){
        return gold(Component.literal(Integer.toString(number)));
    }

    /**
     * Marks a value or a key in a longer text.
     */
    public static Component gold(Component text){
        return text.copy().withStyle(ChatFormatting.GOLD);
    }

    public static Component colorName(DyeColor color){
        return Component.translatable("color.minecraft." + color.getName());
    }

    @Override
    public BlockEntity createNewBlockEntity(BlockPos pos, BlockState state){
        return new LaunchPadBlockEntity(pos, state);
    }
}
