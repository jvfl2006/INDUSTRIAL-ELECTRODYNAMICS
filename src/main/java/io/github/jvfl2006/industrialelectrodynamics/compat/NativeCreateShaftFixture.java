package io.github.jvfl2006.industrialelectrodynamics.compat;

import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Only called by the disposable native-world CI fixture with Create installed.
 * Uses ordinary Create gameplay blocks; no injected speed or synthetic drive. */
public final class NativeCreateShaftFixture {
    private NativeCreateShaftFixture(){}
    private static Block block(String path){
        return BuiltInRegistries.BLOCK.get(new ResourceLocation("create",path));
    }
    public static String diagnostics(ServerLevel level,BlockPos pos){
        if(!(level.getBlockEntity(pos) instanceof KineticBlockEntity motor))return "missing kinetic block entity at "+pos;
        return "pos="+pos+" generated="+motor.getGeneratedSpeed()+" theoretical="+motor.getTheoreticalSpeed()
            +" observed="+motor.getSpeed()+" overstressed="+motor.isOverStressed()+" network="+motor.network;
    }
    public static void configureSpeed(ServerLevel level,BlockPos pos,int rpm){
        if(!(level.getBlockEntity(pos) instanceof CreativeMotorBlockEntity motor))throw new IllegalStateException("Missing fixture motor");
        motor.generatedSpeed.setValue(rpm);
        if(motor.generatedSpeed.getValue()!=rpm)throw new IllegalStateException("Fixture motor rejected speed");
    }
    public static BlockState shaft(ServerLevel level,BlockPos pos){
        var block=block("shaft");
        var state=block.defaultBlockState();
        if(!(block instanceof IRotate rotate)||!state.hasProperty(BlockStateProperties.AXIS))
            throw new IllegalStateException("Create shaft not available");
        state=state.setValue(BlockStateProperties.AXIS,Direction.Axis.X);
        if(!rotate.hasShaftTowards(level,pos,state,Direction.WEST)||!rotate.hasShaftTowards(level,pos,state,Direction.EAST))
            throw new IllegalStateException("Create shaft does not connect on X");
        return state;
    }
    public static BlockState motor(ServerLevel level,BlockPos pos){
        var block=block("creative_motor");
        if(!(block instanceof IRotate rotate))throw new IllegalStateException("Create creative motor not available");
        var state=block.defaultBlockState();
        if(state.hasProperty(BlockStateProperties.FACING)){
            for(var direction:Direction.values()){
                var candidate=state.setValue(BlockStateProperties.FACING,direction);
                if(rotate.hasShaftTowards(level,pos,candidate,Direction.WEST)
                    &&!rotate.hasShaftTowards(level,pos,candidate,Direction.EAST))return candidate;
            }
        }
        for(var candidate:block.getStateDefinition().getPossibleStates()){
            if(rotate.hasShaftTowards(level,pos,candidate,Direction.WEST)
                &&!rotate.hasShaftTowards(level,pos,candidate,Direction.EAST))return candidate;
        }
        throw new IllegalStateException("No Create creative motor state exposes a west shaft");
    }
}
