package io.github.jvfl2006.industrialelectrodynamics.ics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Local game input sources for the virtual telemetry bus; never relay HBM commands. */
public final class RorInputBlock extends Block {
    public enum Role{TRANSMITTER,KEYPAD,LEVER}
    public static final IntegerProperty SIGNALS=IntegerProperty.create("signals",0,15);
    public static final net.minecraft.world.level.block.state.properties.DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    private final Role role;
    public RorInputBlock(Properties props,Role role){super(props);this.role=role;registerDefaultState(defaultBlockState().setValue(SIGNALS,0).setValue(FACING,Direction.NORTH));}
    public Role role(){return role;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(SIGNALS,FACING);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){return defaultBlockState().setValue(FACING,ctx.getHorizontalDirection().getOpposite());}
    @Override public BlockState rotate(BlockState state,Rotation rotation){return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));}
    @Override public BlockState mirror(BlockState state,Mirror mirror){return rotate(state,mirror.getRotation(state.getValue(FACING)));}
    private void readRedstone(BlockState state,Level level,BlockPos pos){
        if(role!=Role.TRANSMITTER||level.isClientSide)return;
        int signal=Math.max(0,Math.min(15,level.getBestNeighborSignal(pos)));
        if(signal!=state.getValue(SIGNALS))level.setBlock(pos,state.setValue(SIGNALS,signal),Block.UPDATE_CLIENTS);
    }
    @Override public void onPlace(BlockState state,Level level,BlockPos pos,BlockState old,boolean moving){super.onPlace(state,level,pos,old,moving);if(!state.is(old.getBlock()))readRedstone(state,level,pos);}
    @Override public void neighborChanged(BlockState state,Level level,BlockPos pos,Block block,BlockPos neighbor,boolean moving){readRedstone(state,level,pos);}
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(role==Role.TRANSMITTER||hand!=InteractionHand.MAIN_HAND||player.isSpectator()||!player.getAbilities().mayBuild||!level.mayInteract(player,pos))return InteractionResult.PASS;
        if(!level.isClientSide){
            double x=hit.getLocation().x-pos.getX(),z=hit.getLocation().z-pos.getZ(),y=hit.getLocation().y-pos.getY();
            double horizontal=switch(state.getValue(FACING)){case NORTH->1-x;case SOUTH->x;case EAST->1-z;case WEST->z;default->x;};
            int slot=(horizontal>=0.5?1:0)+(role==Role.KEYPAD&&y<0.5?2:0);
            int mask=state.getValue(SIGNALS),bit=1<<slot;int next=role==Role.KEYPAD?mask|bit:mask^bit;
            level.setBlock(pos,state.setValue(SIGNALS,next),Block.UPDATE_CLIENTS);
            if(role==Role.KEYPAD)level.scheduleTick(pos,this,20);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("ied.rormulti.input_changed",slot+1,(next&bit)!=0?1:0),true);
        }return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){if(role==Role.KEYPAD&&state.getValue(SIGNALS)!=0)level.setBlock(pos,state.setValue(SIGNALS,0),Block.UPDATE_CLIENTS);}
    public void observe(ServerLevel level,BlockPos pos,BlockState state){
        var bus=IcsServerTelemetry.bus(level);long now=level.getGameTime();int value=state.getValue(SIGNALS);
        if(role==Role.TRANSMITTER){bus.publish(IcsServerTelemetry.key(level,pos,"redstone"),now,value,"");return;}
        int count=role==Role.KEYPAD?4:2;String prefix=role==Role.KEYPAD?"button_":"lever_";
        for(int i=0;i<count;i++)bus.publish(IcsServerTelemetry.key(level,pos,prefix+(i+1)),now,(value&(1<<i))!=0?1:0,"bool");
    }
}
