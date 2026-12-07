package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.RotorBehaviour;
import java.util.function.Consumer;
/** Common side-safe bridge. The client installs the audio callback at setup. */
public final class GeneratorAudioHooks {
    private GeneratorAudioHooks(){}
    private static Consumer<RotorBehaviour> clientTick=r->{};
    public static void install(Consumer<RotorBehaviour> callback){clientTick=callback;}
    public static void tick(RotorBehaviour rotor){clientTick.accept(rotor);}
}
