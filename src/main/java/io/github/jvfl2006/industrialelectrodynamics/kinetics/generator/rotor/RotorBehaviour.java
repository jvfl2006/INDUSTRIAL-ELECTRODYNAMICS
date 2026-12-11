/*
 * Copyright 2025 patryk3211
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Modified for IED: native namespace and isolated generator boundary.
package io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor;

import io.github.jvfl2006.industrialelectrodynamics.base.IedBaseBlockEntity;
import io.github.jvfl2006.industrialelectrodynamics.base.IedBehaviourType;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import io.github.jvfl2006.industrialelectrodynamics.base.SegmentedBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IRotor;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.RotationalDynamics;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.IRotorAssemblyPart;

import io.github.jvfl2006.industrialelectrodynamics.physics.AcShaftDrive;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import static io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.AbstractRotorBlock.AXIS;

public class RotorBehaviour extends SegmentedBehaviour<RotorBehaviour> implements IRotor {
    public static final IedBehaviourType<RotorBehaviour> TYPE = new IedBehaviourType<>("generator_rotor");
    private static final int OVERSPEED_TICKS = 5;

    // Energy values get loaded from NBT.
    protected float totalForce = 0;
    private float committedElectromagneticTorque = 0;
    private int committedAcTick=Integer.MIN_VALUE;
    private double committedAcAngle,committedAcPower;
    public float prevForce = 0;
    protected float angularVelocity = 0;
    private final float individualInertia;

    // Segment count and inertia get calculated from added segments every time.
    private float inertia = 0;
    private int segmentCount = 0;

	/* This is the OLD Angular Velocity; by keeping track of its value over 
	time, we might be able to perform derivative calculations */
	private float oldAngVel = 0;

    // Angle is only for rendering and doesn't have to be saved.
    private float angle = 0;
    private int overspeedTicks = 0;

    private boolean hasSoundSource = false;
    private IForceSource forceSupplier = null;

    public float power;

    private final float damageRadius;
    private AABB hurtBB;
    private BlockState bbState;
    private DamageSource dmgSource;

    public RotorBehaviour(IedBaseBlockEntity be, float inertia, float damageRadius) {
        super(be, 8, segment -> segment.damageRadius > 0);
        this.individualInertia = inertia;
        this.damageRadius = damageRadius;
        setLazyTickRate(100);
    }

    public void forceSource(IForceSource availableForce) {
        this.forceSupplier = availableForce;
    }

    @Override
    protected List<RotorBehaviour> getConnected() {
        var world = getWorld();
        assert world != null;

        var state = blockEntity.getBlockState();
        if(!(state.getBlock() instanceof IRotorAssemblyPart assembly))
            return List.of();
        var pos = getPos();

        var checkDirs = new ArrayList<Direction>();
        for(var dir : Direction.values()) {
            if(assembly.canConnect(state, dir))
                checkDirs.add(dir);
        }
        List<RotorBehaviour> entities = new LinkedList<>();
        for(var dir : checkDirs) {
            if(!world.hasChunkAt(pos.relative(dir)))continue;
            var rotor = get(world, pos.relative(dir), getType());
            if(rotor == null)
                continue;
            var otherState = rotor.blockEntity.getBlockState();
            if(otherState.getBlock() instanceof IRotorAssemblyPart assemblyPart) {
                if(!assemblyPart.canConnect(otherState, dir.getOpposite()))
                    continue;
                entities.add(rotor);
            }
        }
        return entities;
    }

    @Override
    public IedBehaviourType<RotorBehaviour> getType() {
        return TYPE;
    }

    @Nullable
    public Direction.Axis getAxis() {
        var state = blockEntity.getBlockState();
        if(state.hasProperty(AXIS))
            return state.getValue(AXIS);
        return null;
    }

    @Override
    protected void makeController() {
        super.makeController();
        inertia = individualInertia;
        segmentCount = 1;
		oldAngVel = 0;
    }

    @Override
    protected void makePeripheral(RotorBehaviour controller) {
        super.makePeripheral(controller);
        hasSoundSource = false;
    }


    @Override
    public void read(CompoundTag compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        if(compound.contains("AngularVelocity")) {
            angularVelocity = compound.getFloat("AngularVelocity");
            if(!Float.isFinite(angularVelocity))
                angularVelocity = 0;
        }
    }

    @Override
    public void write(CompoundTag compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.putFloat("AngularVelocity", angularVelocity);
    }

    @Override protected void beforeRebuildSegments(){inertia=individualInertia;segmentCount=1;}

    @Override
    public void segmentAdded(RotorBehaviour segment) {
        super.segmentAdded(segment);
        var momentum = angularVelocity * inertia + segment.angularVelocity * segment.individualInertia;
        inertia += segment.individualInertia;
        angularVelocity = momentum / inertia;
        segmentCount += 1;
    }

    @Override
    public void segmentRemoved(RotorBehaviour segment) {
        super.segmentRemoved(segment);
        inertia -= segment.individualInertia;
        segmentCount -= 1;
    }

    public void applyTickForce(float force) {
        var controller = getControllerOrThis();
        if(controller.inertia <= 0) {
            // Not initialized yet (most likely)
            return;
        }
        if(Float.isFinite(force) && Math.abs(force) > 0.001f) {
            controller.totalForce += force;
        }
    }

    /** Apply an already solved AC electromagnetic momentum step once, before
     * the world tick applies friction and external drive torque. Unlike the
     * legacy queued DC torque this must not be integrated or clipped again. */
    public boolean applySolvedElectromagneticStep(float expectedRpm,float expectedInertia,double finalRpm,double torque) {
        var controller=getControllerOrThis();
        float next=(float)finalRpm,force=(float)torque;
        if(!Float.isFinite(next)||!Float.isFinite(force)||controller.inertia<=0||
            controller.inertia!=expectedInertia||controller.angularVelocity!=expectedRpm)return false;
        controller.angularVelocity=next;
        controller.committedElectromagneticTorque+=force;
        return true;
    }

    public record AcCapture(List<IForceSource> suppliers,List<AcShaftDrive.Input> inputs,double frictionNm){
        public AcCapture{suppliers=List.copyOf(suppliers);inputs=List.copyOf(inputs);}
    }
    /** Capture mechanical topology once per server tick, outside Newton trials. */
    public AcCapture captureAcDrive(){
        var controller=getControllerOrThis();
        var suppliers=new ArrayList<IForceSource>();var inputs=new ArrayList<AcShaftDrive.Input>();
        controller.forEachSegment(segment->{
            var source=segment.forceSupplier;if(source==null)return;
            double target=source.forceSpeed(),shaft=source.sampledSourceRpm((float)target);
            double limit=source.sourceForce(controller.angularVelocity);
            if(!Double.isFinite(target)||!Double.isFinite(shaft)||!Double.isFinite(limit)||limit<0||
                Math.abs(shaft)>30000||Math.abs(target)>Math.abs(shaft)+1e-6||
                target!=0&&Math.signum(target)!=Math.signum(shaft)){shaft=target=limit=0;}
            suppliers.add(source);inputs.add(new AcShaftDrive.Input(shaft,target,limit));
        });
        return new AcCapture(suppliers,inputs,controller.segmentCount*.25);
    }
    public boolean applySolvedAcStep(float expectedRpm,float expectedInertia,AcCapture capture,AcShaftDrive.Result result){
        var controller=getControllerOrThis();
        if(result==null||result.drives().size()!=capture.suppliers().size()||controller.getWorld()==null||
            controller.getWorld().getServer()==null)return false;
        int tick=controller.getWorld().getServer().getTickCount();
        if(controller.committedAcTick==tick)return false;
        if(!applySolvedElectromagneticStep(expectedRpm,expectedInertia,result.endRpm(),result.reactionTorque()))return false;
        controller.committedAcTick=tick;controller.committedAcAngle=result.angleDelta();
        controller.committedAcPower=0;
        for(int j=0;j<capture.suppliers().size();j++){
            var work=result.drives().get(j);
            capture.suppliers().get(j).receiveSolvedDrive(capture.inputs().get(j),work);
            controller.committedAcPower+=work.rotorJ()/.05;
        }
        return true;
    }

    public float limitForce(float forceIn) {
        var controller = getControllerOrThis();
        if((forceIn > 0 && controller.angularVelocity > 0) || (forceIn < 0 && controller.angularVelocity < 0)) {
            // Matching signs, no change.
            return forceIn;
        }
        // Max force is the force that stops the rotor.
        var maxForce = RotationalDynamics.radiansPerSecond(controller.angularVelocity) * 20 * controller.inertia;
        return (float)(Math.signum(forceIn) * Math.min(Math.abs(forceIn), Math.abs(maxForce)));
    }

    @Override
    public float getAngularVelocity() {
        var controller = getControllerOrThis();
        return controller.angularVelocity;
    }

    @Override
    public float getInertia() {
        var controller = getControllerOrThis();
        return controller.inertia;
    }

    public boolean assemblyReady(){return (isController()||getController().isPresent())&&getInertia()>0;}

    public float nominalStressImpact() {
        // Provisional original values, independent of the old Registrate stress config.
        if (damageRadius > 1) return 128f;
        if (damageRadius > 0) return 32f;
        if (forceSupplier != null) return 32f;
        return 8f;
    }

    public float getAngle() {
        var controller = getControllerOrThis();
        return controller.angle;
    }

    private int ratedRpm(){
        final int[] limit={30000};
        forEachSegment(s->limit[0]=Math.min(limit[0],s.damageRadius>1?1800:s.damageRadius>0?3600:7200));
        return limit[0];
    }
    public static int getMaxRotationSpeed() {
        return 30000;
    }
	/* Get the Proportional constant for calculations */
	public static float getRotorKp() {
		return 0.85f;
	}
	/* And the Derivative, for good measure */
	public static float getRotorKd() {
		return 0.002f;
	}

	/* Sets the old AngVel amd sends the change to the block entity */
	public void setOldAngVel(float value) {
		oldAngVel = value;
	}

	/* Of course, we'll need to get the old AngVel, too, if we want to do
	derivative calculations. */
	public float getOldAngVel() {
		var controller = getControllerOrThis();
		return controller.oldAngVel;
	}

    @Override
    public void lazyTick() {
        super.lazyTick();
        blockEntity.sendData();
    }

    @Override
    public void tick() {
        super.tick();
        if(getWorld()==null)return;
        if(getWorld().isClientSide){
            if(isController()){angle=(angle+angularVelocity*.3f)%360;io.github.jvfl2006.industrialelectrodynamics.GeneratorAudioHooks.tick(this);}
            else{angularVelocity=getAngularVelocity();angle=getAngle();}
            return;
        }
        if(isController()) {
            // Keep RPM for NBT and render compatibility, but integrate torques in SI.
            if (inertia <= 0 || !Float.isFinite(inertia)) { totalForce = 0; return; }
            final double dt=RotationalDynamics.GAME_TICK_SECONDS;
            final float velocity=angularVelocity;
            boolean acSolved=getWorld().getServer()!=null&&committedAcTick==getWorld().getServer().getTickCount();
            double omega=RotationalDynamics.radiansPerSecond(angularVelocity);
            // Electromagnetic torque is sampled once per game tick. Limit a stale braking
            // sample at zero rather than numerically accelerating backwards. Motor torque
            // from rest remains allowed; a fully coupled implicit solver is future work.
            double reaction=totalForce;
            if (omega!=0 && omega*reaction<0)
                reaction=Math.copySign(Math.min(Math.abs(reaction),Math.abs(omega)*inertia/dt),reaction);
            omega=RotationalDynamics.step(omega,inertia,reaction,dt).omega();
            double friction=acSolved?0:RotationalDynamics.brakeTorque(omega,inertia,segmentCount*.25,dt);
            omega=RotationalDynamics.step(omega,inertia,friction,dt).omega();
            angularVelocity=(float)RotationalDynamics.rpm(omega);
            totalForce=(float)(reaction+friction)+committedElectromagneticTorque;
            committedElectromagneticTorque=0;
            power=acSolved?(float)committedAcPower:0;
            if(!acSolved)forEachSegment(segment -> {
                if(segment.forceSupplier == null) return;
                double target=RotationalDynamics.radiansPerSecond(segment.forceSupplier.forceSpeed());
                double current=RotationalDynamics.radiansPerSecond(angularVelocity);
                float maxTorque=segment.forceSupplier.sourceForce(angularVelocity);
                if (!Float.isFinite(maxTorque) || maxTorque<0) maxTorque=0;
                double applied=RotationalDynamics.driveTorque(target,current,inertia,maxTorque,dt);
                var step=RotationalDynamics.step(current,inertia,applied,dt);
                angularVelocity=(float)RotationalDynamics.rpm(step.omega());
                segment.forceSupplier.receiveAppliedTorque((float)applied,maxTorque);
                totalForce+=(float)applied;
                power+=(float)(step.workJ()/dt);
            });
            if (!Float.isFinite(angularVelocity) || Math.abs(angularVelocity)<.01f) angularVelocity=0;
            prevForce = totalForce;
            totalForce = 0;

            if(!getWorld().isClientSide) {
                var V = Math.abs(angularVelocity);
                var Vmax = ratedRpm();
                if(V > Vmax) {
                    if(overspeedTicks++ >= OVERSPEED_TICKS) {
                        // Overspeed for too long
                        getWorld().destroyBlock(getPos(), false);
                        checkConnectivity(this);
                    } else {
                        // Clamp to max speed, if something is still accelerating it, the rotor will be destroyed
                        angularVelocity = Vmax * Math.signum(angularVelocity);
                        blockEntity.sendData();
                    }
                } else if(V <= Vmax) {
                    overspeedTicks = 0;
                }
            }

            angle = (float)((angle + (acSolved?Math.toDegrees(committedAcAngle):velocity * .3)) % 360);
            if(Float.isNaN(angle))
                angle = 0;


            /* Set today's AngVel to be tomorrow's oldAngVel */
            setOldAngVel(angularVelocity);
        } else {
            // Fetch values from controller
            angularVelocity = getAngularVelocity();
            angle = getAngle();
        }
        if(isController()&&getWorld().getGameTime()%10==0)blockEntity.sendData();
        getWorld().blockEntityChanged(getPos());

    }


    public void writeToSync(FriendlyByteBuf buffer) {
        buffer.writeFloat(getControllerOrThis().getAngularVelocity());
    }

    public void readFromSync(FriendlyByteBuf buffer) {
        getControllerOrThis().angularVelocity = buffer.readFloat();
    }

    public interface IForceSource {
        float sourceForce(float velocity);
        float forceSpeed();
        default float sampledSourceRpm(float targetRpm){return targetRpm;}
        default void receiveSolvedDrive(AcShaftDrive.Input input,AcShaftDrive.Work work){receiveAppliedTorque((float)work.averageTorque(),(float)input.limitNm());}
        default void receiveUsedForce(float percent) { }
        default void receiveAppliedTorque(float torqueNm, float maximumNm) {
            receiveUsedForce(maximumNm<=0 ? 0 : Math.abs(torqueNm)/maximumNm);
        }
    }
}
