package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.RotorBehaviour;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
/** Local commutator sparks depend on solved current and shaft speed, not render frames. */
final class GeneratorWorldEffects {
    private GeneratorWorldEffects(){}
    static void commutator(RotorBehaviour rotor,double current){
        if(!(rotor.getWorld() instanceof ServerLevel level)||!Double.isFinite(current)||Math.abs(current)<.15||Math.abs(rotor.getAngularVelocity())<32)return;
        var state=level.getBlockState(rotor.getPos());
        if(!(state.getBlock() instanceof GeneratorElectricalBlock.Commutator))return;
        double probability=Math.min(.75,Math.abs(current)*Math.abs(rotor.getAngularVelocity())/12000.0);
        if(level.random.nextDouble()>=probability)return;
        var axis=state.getValue(GeneratorElectricalBlock.AXIS);
        var center=rotor.getPos().getCenter();
        var brush=axis==Direction.Axis.X?Direction.NORTH:Direction.EAST;
        for(int sign:new int[]{-1,1}){
            double x=center.x+brush.getStepX()*sign*.32,y=center.y,z=center.z+brush.getStepZ()*sign*.32;
            level.sendParticles(GeneratorParticles.SPARK.get(),x,y,z,3,.045,.045,.045,.075);
        }
        if(level.random.nextFloat()<.15f)level.playSound(null,rotor.getPos(),ElectricalSounds.SPARK.get(),SoundSource.BLOCKS,.18f,1.2f);
    }
}
