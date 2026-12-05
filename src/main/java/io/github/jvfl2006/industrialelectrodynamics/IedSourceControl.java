package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import net.minecraft.network.chat.Component;

/** Common source controls, independent of the installed electrical backend. */
interface IedSourceControl {
    void configure(SourceSettings settings);
    void setEnabled(boolean enabled);
    void earthReference(boolean grounded);
    Component report();
}
