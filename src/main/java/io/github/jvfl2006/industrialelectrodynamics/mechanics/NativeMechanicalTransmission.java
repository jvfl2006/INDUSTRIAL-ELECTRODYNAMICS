package io.github.jvfl2006.industrialelectrodynamics.mechanics;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Resident-only serial transmission adapter. Each gearbox is a signed ratio with 98% efficiency.
 * The prime mover is a controlled-speed test source; the actual rotor stores kinetic energy.
 * General branched compliant networks use the separately tested RigidShaftTrain foundation. */
public final class NativeMechanicalTransmission {
    private NativeMechanicalTransmission(){}
    public static final double GEAR_EFFICIENCY=.98;
    public static final int MAX_PARTS=64;
    private record Stage(MechanicalMachineEntity view,double downstreamRatio,double downstreamEfficiency){}
    public record Link(MechanicalEndpoint endpoint,double ratio,double efficiency,List<Stage> stages,MechanicalMachineEntity governor){
        public Link(MechanicalEndpoint endpoint,double ratio,double efficiency,List<Stage> stages){this(endpoint,ratio,efficiency,stages,null);}
        public MechanicalEndpoint.Drive drive(){
            var d=endpoint.drive();
            return new MechanicalEndpoint.Drive(d.rpm()*ratio,d.torqueLimitNm()*efficiency/Math.abs(ratio));
        }
        public void draw(double torque,double rpm){
            endpoint.draw(Math.abs(torque)*Math.abs(ratio)/efficiency,rpm/ratio);
            for(var s:stages)s.view().sample(rpm/s.downstreamRatio(),Math.abs(torque)*Math.abs(s.downstreamRatio())/s.downstreamEfficiency());
        }
        public double load(double rotorRpm,double maxRotorTorque){
            double limit=maxRotorTorque*Math.abs(ratio)*efficiency;
            return endpoint.load(rotorRpm/ratio,limit)/(Math.abs(ratio)*efficiency);
        }
        /** Inertia reflected to the generator shaft using the gearbox ratio. */
        public double coupledInertia(){
            if(ratio<=0||!Double.isFinite(ratio))return 0; // the steam turbine shaft is forward-only
            double j=endpoint.coupledInertia();
            return Double.isFinite(j)&&j>0?j/(ratio*ratio):0;
        }
        public double coupledRpm(){return endpoint.coupledRpm()*ratio;}
        /** Apply the opposite shaft impulse and account for gearbox loss. */
        public void coupledTorque(double generatorTorque,double generatorRpm,double dt){
            if(coupledInertia()<=0)return;
            double sourceTorque=generatorTorque>=0?generatorTorque*ratio/efficiency:generatorTorque*ratio*efficiency;
            endpoint.coupledTorque(sourceTorque,generatorRpm/ratio,dt);
            for(var s:stages)s.view().sample(generatorRpm/s.downstreamRatio(),
                Math.abs(generatorTorque)*Math.abs(s.downstreamRatio()));
        }
        public void delivered(double torque,double rpm){
            endpoint.delivered(Math.abs(torque)*Math.abs(ratio)*efficiency,rpm/ratio);
            for(var s:stages)s.view().sample(rpm/s.downstreamRatio(),Math.abs(torque)*Math.abs(s.downstreamRatio())*s.downstreamEfficiency());
        }
    }
    private static BlockEntity resident(Level level,BlockPos p){
        if(!level.hasChunkAt(p))return null;
        if(level instanceof ServerLevel s){var c=s.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);return c==null?null:c.getBlockEntity(p);}
        return level.getBlockEntity(p);
    }
    public static Link resolve(Level level,BlockPos clutch,Direction outward){
        if(level==null)return null;
        double ratio=1,efficiency=1;
        List<Stage> stages=new ArrayList<>();MechanicalMachineEntity governor=null;
        for(int n=1;n<=MAX_PARTS;n++){
            BlockEntity e=resident(level,clutch.relative(outward,n));
            if(e instanceof MechanicalMachineEntity m&&(m.kind()==MechanicalMachineBlock.Kind.SHAFT||m.kind()==MechanicalMachineBlock.Kind.GEARBOX||m.kind()==MechanicalMachineBlock.Kind.GOVERNOR)){
                if(m.facing().getAxis()!=outward.getAxis())return null;
                stages.add(new Stage(m,ratio,efficiency));
                if(m.kind()==MechanicalMachineBlock.Kind.GOVERNOR){if(governor!=null)return null;governor=m;}
                if(m.kind()==MechanicalMachineBlock.Kind.GEARBOX){
                    ratio*=m.facing()==outward.getOpposite()?m.ratio():1/m.ratio();
                    efficiency*=GEAR_EFFICIENCY;
                    if(!Double.isFinite(ratio)||Math.abs(ratio)<1e-4||Math.abs(ratio)>1e4)return null;
                }
            }else if(e instanceof MechanicalEndpoint endpoint&&endpoint.accepts(outward.getOpposite())){
                return new Link(endpoint,ratio,efficiency,List.copyOf(stages),governor);
            }else return null;
        }
        return null;
    }
}
