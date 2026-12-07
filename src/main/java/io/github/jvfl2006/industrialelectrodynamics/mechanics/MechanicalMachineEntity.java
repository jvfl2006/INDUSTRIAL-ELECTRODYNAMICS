package io.github.jvfl2006.industrialelectrodynamics.mechanics;
import io.github.jvfl2006.industrialelectrodynamics.base.IedBaseBlockEntity;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.RotationalDynamics;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import java.util.Locale;

public final class MechanicalMachineEntity extends IedBaseBlockEntity implements MechanicalEndpoint {
    private static final double[] RATIOS={1,2,4,8,16,32,.5,.25,.125,.0625};
    private static final double[] SPEEDS={0,64,128,256,512,1200,1800,3600,7200};
    private static final double[] TORQUES={100,250,500,1000,2500,5000};
    private int ratioIndex, speedIndex=3, torqueIndex=2;
    private boolean reverse;
    private double measuredRpm, measuredTorque, power, cumulativeJ;
    private long sampleTick=Long.MIN_VALUE,energyTick=Long.MIN_VALUE;
    public MechanicalMachineEntity(BlockEntityType<?> type,BlockPos p,BlockState s){super(type,p,s);}
    public MechanicalMachineBlock.Kind kind(){return ((MechanicalMachineBlock)getBlockState().getBlock()).kind;}
    public Direction facing(){return getBlockState().getValue(MechanicalMachineBlock.FACING);}
    public double ratio(){return RATIOS[ratioIndex]*(reverse?-1:1);}
    public double speed(){return level!=null&&sampleTick==level.getGameTime()?measuredRpm:0;}
    @Override public boolean accepts(Direction face){return face==facing()&&kind()!=MechanicalMachineBlock.Kind.DISCONNECTED_PORT;}
    @Override public Drive drive(){
        if(kind()!=MechanicalMachineBlock.Kind.DRIVE)return Drive.OFF;
        return new Drive(SPEEDS[speedIndex]*(reverse?-1:1),TORQUES[torqueIndex]);
    }
    @Override public double load(double rpm,double maximumNm){
        if(kind()!=MechanicalMachineBlock.Kind.BRAKE||rpm==0)return 0;
        return Math.min(TORQUES[torqueIndex],Math.max(0,maximumNm));
    }
    @Override public void draw(double torque,double rpm){sample(rpm,torque);}
    @Override public void delivered(double torque,double rpm){sample(rpm,torque);}
    public void sample(double rpm,double torque){
        if(level==null||level.isClientSide||!Double.isFinite(rpm)||!Double.isFinite(torque))return;
        measuredRpm=rpm;measuredTorque=Math.abs(torque);power=Math.abs(RotationalDynamics.power(torque,RotationalDynamics.radiansPerSecond(rpm)));
        sampleTick=level.getGameTime();
        if(energyTick!=sampleTick){cumulativeJ+=power*.05;energyTick=sampleTick;}
        setChanged();
    }
    public void adjust(boolean shift,boolean creative){
        switch(kind()){
            case GEARBOX->{if(shift)reverse=!reverse;else ratioIndex=(ratioIndex+1)%RATIOS.length;}
            case DRIVE->{if(!creative)return;if(shift)torqueIndex=(torqueIndex+1)%TORQUES.length;else speedIndex=(speedIndex+1)%SPEEDS.length;}
            case BRAKE->{if(shift)torqueIndex=(torqueIndex+1)%TORQUES.length;}
            default->{return;}
        }
        notifyUpdate();
    }
    public String report(){
        String spec=switch(kind()){
            case DRIVE->String.format(Locale.ROOT,"Creative drive: %.0f RPM / %.0f N m limit",drive().rpm(),drive().torqueLimitNm());
            case GEARBOX->String.format(Locale.ROOT,"Transmission ratio %.4f",ratio());
            case BRAKE->String.format(Locale.ROOT,"Dynamometer: %.0f N m load",TORQUES[torqueIndex]);
            case DISCONNECTED_PORT->"Create not installed; interface inactive";
            default->"Native bearing shaft";
        };
        boolean recent=level!=null&&sampleTick>=level.getGameTime()-2;
        return String.format(Locale.ROOT,"%s | %.1f RPM | %.2f N m | %.1f W | %.1f J",spec,recent?measuredRpm:0,recent?measuredTorque:0,recent?power:0,cumulativeJ);
    }
    @Override protected void read(CompoundTag t,boolean client){
        super.read(t,client);ratioIndex=Math.floorMod(t.getInt("Ratio"),RATIOS.length);
        speedIndex=t.contains("Speed")?Math.floorMod(t.getInt("Speed"),SPEEDS.length):3;
        torqueIndex=t.contains("Torque")?Math.floorMod(t.getInt("Torque"),TORQUES.length):2;
        reverse=t.getBoolean("Reverse");cumulativeJ=t.getDouble("Energy");if(!Double.isFinite(cumulativeJ)||cumulativeJ<0)cumulativeJ=0;
    }
    @Override protected void write(CompoundTag t,boolean client){
        super.write(t,client);t.putInt("Ratio",ratioIndex);t.putInt("Speed",speedIndex);t.putInt("Torque",torqueIndex);
        t.putBoolean("Reverse",reverse);t.putDouble("Energy",cumulativeJ);
    }
}
