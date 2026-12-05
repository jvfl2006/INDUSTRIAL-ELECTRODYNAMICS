package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Identical property objects for native and legacy battery structure views. */
final class BatteryVisualProperties {
    static final BooleanProperty SEALED=BooleanProperty.create("sealed"),REVERSED=BooleanProperty.create("reversed");
    private BatteryVisualProperties(){}
}
