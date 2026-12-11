package io.github.jvfl2006.industrialelectrodynamics.mechanics;
import io.github.jvfl2006.industrialelectrodynamics.base.IedBaseBlockEntity;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.RotationalDynamics;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import java.util.Locale;
import java.util.UUID;
import io.github.jvfl2006.industrialelectrodynamics.physics.GovernorControl;

public final class MechanicalMachineEntity extends IedBaseBlockEntity implements MechanicalEndpoint {
    private static final double[] RATIOS={1,2,4,8,16,32,.5,.25,.125,.0625};
    private static final double[] SPEEDS={0,64,128,256,512,1200,1800,3600,7200};
    private static final double[] TORQUES={100,250,500,1000,2500,5000,10000,30000,100000,250000,500000};
    private int ratioIndex, speedIndex=3, torqueIndex=2;
    private boolean reverse;
    private UUID governorToken=UUID.randomUUID();
    private GovernorControl.Settings governor=new GovernorControl.Settings(1800,false,.04,2,1,2);
    private GovernorControl.State governorState=GovernorControl.State.fresh();
    private boolean governorEnabled,governorFrequencyMode;private int governorPoles=4;
    private double governorHz=60,governorActual,governorTarget,governorTorque,governorSource,governorSlipJ;
    private long governorTick=Long.MIN_VALUE;private boolean governorLimited;
    public boolean governor(){return kind()==MechanicalMachineBlock.Kind.GOVERNOR;}
    public GovernorControl.Command regulate(double actual,double source,double available,double previousTorque){
        if(!governor())throw new IllegalStateException("Not governor");
        var command=GovernorControl.step(governor,governorState,governorEnabled,actual,source,available,previousTorque,.05);
        governorState=command.state();governorActual=actual;governorSource=source;governorTarget=command.targetRpm();governorTorque=command.torqueLimit();governorLimited=command.limited();
        governorTick=level==null?Long.MIN_VALUE:level.getGameTime();setChanged();return command;
    }
    public void governorSlip(double joules){if(governor()&&Double.isFinite(joules)&&joules>=0){governorSlipJ+=joules;setChanged();}}
    public void configureGovernor(CompoundTag t){
        if(!governor()||!t.hasUUID("govToken")||!governorToken.equals(t.getUUID("govToken")))throw new IllegalArgumentException("Stale governor control");
        if(t.getBoolean("reset")){if(Math.abs(governorActual)>10&&level!=null&&governorTick>=level.getGameTime()-2)throw new IllegalArgumentException("Stop rotor first");governorState=GovernorControl.State.fresh();governorEnabled=false;setChanged();return;}
        boolean frequency=t.getBoolean("frequencyMode");int poles=t.getInt("poles");
        if(!io.github.jvfl2006.industrialelectrodynamics.physics.AlternatorPhysics.validPoles(poles))throw new IllegalArgumentException("Invalid poles");
        double hz=t.getDouble("hz");if(!Double.isFinite(hz)||hz<1||hz>400)throw new IllegalArgumentException("Invalid Hz");
        double target=frequency?120*hz/poles:t.getDouble("rpm");
        var next=new GovernorControl.Settings(target,t.getBoolean("droop"),t.getDouble("droopFraction"),t.getDouble("kp"),t.getDouble("ki"),t.getDouble("ramp"));
        governor=next;governorFrequencyMode=frequency;governorPoles=poles;governorHz=hz;governorEnabled=t.getBoolean("enabled")&&!governorState.tripped();setChanged();
    }
    public CompoundTag governorPanel(){
        var t=new CompoundTag();t.putString("kind","mechanical_governor");t.putUUID("govToken",governorToken);
        t.putDouble("rpm",governor.rpm());t.putBoolean("frequencyMode",governorFrequencyMode);t.putInt("poles",governorPoles);t.putDouble("hz",governorHz);t.putBoolean("droop",governor.droop());t.putDouble("droopFraction",governor.droopFraction());t.putDouble("kp",governor.kp());t.putDouble("ki",governor.ki());t.putDouble("ramp",governor.ramp());t.putBoolean("enabled",governorEnabled);t.putBoolean("tripped",governorState.tripped());t.putDouble("slipJ",governorSlipJ);
        boolean fresh=level!=null&&governorTick>=level.getGameTime()-2;t.putBoolean("measured",fresh);
        if(fresh){t.putDouble("actual",governorActual);t.putDouble("source",governorSource);t.putDouble("target",governorTarget);t.putDouble("torque",governorTorque);t.putDouble("opening",governorState.opening());t.putDouble("actualHz",Math.abs(governorActual)*governorPoles/120);t.putBoolean("limited",governorLimited);}
        return t;
    }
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
    @Override public String diagnostic(){return report()+" pos="+worldPosition.toShortString()+" ratio="+ratio();}
    public String report(){
        String spec=switch(kind()){
            case DRIVE->String.format(Locale.ROOT,"Creative drive: %.0f RPM / %.0f N m limit",drive().rpm(),drive().torqueLimitNm());
            case GEARBOX->String.format(Locale.ROOT,"Transmission ratio %.4f",ratio());
            case BRAKE->String.format(Locale.ROOT,"Dynamometer: %.0f N m load",TORQUES[torqueIndex]);
            case DISCONNECTED_PORT->"Create not installed; interface inactive";
            case GOVERNOR->"Governor / clutch control";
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
        if(t.contains("IEDGovernor",10)){var n=t.getCompound("IEDGovernor");
            if(n.hasUUID("govToken"))governorToken=n.getUUID("govToken");
            try{governor=new GovernorControl.Settings(n.getDouble("rpm"),n.getBoolean("droop"),n.getDouble("droopFraction"),n.getDouble("kp"),n.getDouble("ki"),n.getDouble("ramp"));governorEnabled=n.getBoolean("enabled");governorState=new GovernorControl.State(0,0,n.getBoolean("tripped"));governorFrequencyMode=n.getBoolean("frequencyMode");governorHz=n.getDouble("hz");governorPoles=n.getInt("poles");governorSlipJ=Math.max(0,n.getDouble("slipJ"));}catch(IllegalArgumentException ex){governorEnabled=false;governorState=new GovernorControl.State(0,0,true);}
        }
    }
    @Override protected void write(CompoundTag t,boolean client){
        super.write(t,client);t.putInt("Ratio",ratioIndex);t.putInt("Speed",speedIndex);t.putInt("Torque",torqueIndex);
        t.putBoolean("Reverse",reverse);t.putDouble("Energy",cumulativeJ);if(governor())t.put("IEDGovernor",governorPanel());
    }
}
