package io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.winding;
import net.minecraft.core.Direction;
/** The world electrical authority supplies a solved winding field, never an independent source. */
public interface GeneratorFieldProvider {
    Direction.Axis magneticAxis();
    double solvedField();
}
