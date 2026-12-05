package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile;
final class EquipmentMotionProperties {
    static final BooleanProperty CLOSED=BooleanProperty.create("closed"),TRIPPED=BooleanProperty.create("tripped"),FAULT=BooleanProperty.create("fault");
    static final IntegerProperty MOTION=IntegerProperty.create("motion",0,MotionProfile.STEPS),FAN=IntegerProperty.create("fan",0,3);
    private EquipmentMotionProperties(){}
}
