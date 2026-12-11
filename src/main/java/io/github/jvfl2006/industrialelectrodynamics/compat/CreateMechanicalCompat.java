package io.github.jvfl2006.industrialelectrodynamics.compat;

import io.github.jvfl2006.industrialelectrodynamics.mechanics.MechanicalEndpoint;
import io.github.jvfl2006.industrialelectrodynamics.mechanics.MechanicalServerConfig;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.CreateStressCalibration;
import com.simibubi.create.content.kinetics.base.*;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.core.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import java.util.function.Supplier;

/** All direct kinetic API usage is confined to this optional adapter. */
public final class CreateMechanicalCompat {
    private CreateMechanicalCompat(){}
    public static Block block(net.minecraft.world.level.block.state.BlockBehaviour.Properties p,Supplier<BlockEntityType<?>> type){return new PortBlock(p,type);}
    public static BlockEntity entity(BlockEntityType<?> type,BlockPos pos,BlockState s){return new PortEntity(type,pos,s);}
    public static Float speedAt(Level level,BlockPos pos,Direction face){
        if(!level.hasChunkAt(pos))return null;
        var state=level.getBlockState(pos);
        return state.getBlock() instanceof IRotate r&&r.hasShaftTowards(level,pos,state,face)
            &&level.getBlockEntity(pos) instanceof KineticBlockEntity be?be.getSpeed():null;
    }
    private static final class PortBlock extends DirectionalKineticBlock implements IBE<PortEntity>{
        private final Supplier<BlockEntityType<?>> type;
        PortBlock(Properties p,Supplier<BlockEntityType<?>> type){super(p);this.type=type;}
        @Override public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(FACING,c.getClickedFace().getOpposite());}
        @Override public boolean hasShaftTowards(LevelReader w,BlockPos p,BlockState s,Direction face){return face==s.getValue(FACING);}
        @Override public Direction.Axis getRotationAxis(BlockState s){return s.getValue(FACING).getAxis();}
        @Override public Class<PortEntity> getBlockEntityClass(){return PortEntity.class;}
        @Override @SuppressWarnings("unchecked") public BlockEntityType<? extends PortEntity> getBlockEntityType(){return (BlockEntityType<PortEntity>)type.get();}
    }
    private static final class PortEntity extends GeneratingKineticBlockEntity implements MechanicalEndpoint {
        private int generated;
        private float demandedImpact,providedImpact,motorLoad;
        private long requested=Long.MIN_VALUE;
        private boolean motor;
        PortEntity(BlockEntityType<?> t,BlockPos p,BlockState s){super(t,p,s);}
        @Override public boolean accepts(Direction face){return face==getBlockState().getValue(PortBlock.FACING).getOpposite();}
        private void publish(){
            if(level==null||level.isClientSide||!hasNetwork())return;
            var n=getOrCreateNetwork();
            if(n.members.containsKey(this)&&Math.abs(n.members.get(this)-calculateStressApplied())>1e-5f)n.updateStressFor(this,calculateStressApplied());
            if(n.sources.containsKey(this)&&Math.abs(n.sources.get(this)-calculateAddedStressCapacity())>1e-5f)n.updateCapacityFor(this,calculateAddedStressCapacity());
        }
        private void setGenerated(int next){
            if(generated!=next){generated=next;updateGeneratedRotation();}
        }
        private void request(boolean output){
            if(level==null)return;
            requested=level.getGameTime();
            if(motor!=output){motor=output;demandedImpact=0;providedImpact=0;setGenerated(0);publish();}
        }
        @Override public String diagnostic(){
            var out=new StringBuilder("create_interface pos=").append(worldPosition.toShortString())
                .append(" rpm=").append(getSpeed()).append(" theoretical_rpm=").append(getTheoreticalSpeed())
                .append(" capacity_SU=").append(capacity).append(" demand_SU=").append(stress)
                .append(" own_impact=").append(demandedImpact).append(" scale=").append(MechanicalServerConfig.createTorqueScale())
                .append(" stress_enabled=").append(IRotate.StressImpact.isEnabled());
            if(level!=null&&hasNetwork()){
                var n=getOrCreateNetwork();
                for(var entry:n.sources.entrySet()){
                    var source=entry.getKey();
                    out.append(" source={pos=").append(source.getBlockPos().toShortString())
                        .append(",block=").append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(source.getBlockState().getBlock()))
                        .append(",rpm=").append(source.getSpeed()).append(",capacity_impact=").append(entry.getValue()).append("}");
                }
            }
            return out.toString();
        }
        @Override public Drive drive(){
            request(false);
            if(getSpeed()==0||!hasNetwork())return Drive.OFF;
            var n=getOrCreateNetwork();
            if(!n.members.containsKey(this))return Drive.OFF;
            double available=IRotate.StressImpact.isEnabled()?CreateStressCalibration.availableTorque(capacity,stress,n.members.get(this),getTheoreticalSpeed(),MechanicalServerConfig.createTorqueScale())*.999999:1e6;
            return new Drive(getSpeed(),Math.max(0,available));
        }
        @Override public void draw(double torque,double rpm){
            if(motor)return;
            demandedImpact=(float)CreateStressCalibration.impactForTorque(torque,MechanicalServerConfig.createTorqueScale());publish();
        }
        @Override public double load(double rpm,double maxTorque){
            request(true);
            int limit=AllConfigs.server().kinetics.maxRotationSpeed.get();
            if(!Double.isFinite(rpm)||Math.abs(rpm)>limit||maxTorque<=0){providedImpact=0;setGenerated(0);publish();return 0;}
            providedImpact=(float)CreateStressCalibration.impactForTorque(maxTorque,MechanicalServerConfig.createTorqueScale());
            setGenerated((int)rpm);publish();
            if(generated==0||getSpeed()==0||Math.signum(getSpeed())!=Math.signum(generated)||Math.abs(getSpeed()-generated)>.1||hasSource())return 0;
            return Math.min(maxTorque,CreateStressCalibration.torqueForImpact(providedImpact*Math.max(0,Math.min(1,motorLoad)),MechanicalServerConfig.createTorqueScale()));
        }
        @Override public void delivered(double torque,double rpm){}
        @Override public float getGeneratedSpeed(){return generated;}
        @Override public float calculateStressApplied(){lastStressApplied=motor?0:demandedImpact;return lastStressApplied;}
        @Override public float calculateAddedStressCapacity(){lastCapacityProvided=motor?providedImpact:0;return lastCapacityProvided;}
        @Override public void updateFromNetwork(float c,float s,int size){super.updateFromNetwork(c,s,size);motorLoad=c>0?s/c:0;}
        @Override public void tick(){
            super.tick();if(level==null||level.isClientSide)return;
            if(requested!=level.getGameTime()&&requested!=level.getGameTime()-1&&requested!=level.getGameTime()-2){
                if(demandedImpact!=0||providedImpact!=0||generated!=0){demandedImpact=0;providedImpact=0;setGenerated(0);publish();}
            }
        }
    }
}
