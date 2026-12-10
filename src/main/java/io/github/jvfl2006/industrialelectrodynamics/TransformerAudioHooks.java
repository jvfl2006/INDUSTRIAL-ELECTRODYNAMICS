package io.github.jvfl2006.industrialelectrodynamics;
import java.util.function.Consumer;
/** Common side-safe audio bridge; dedicated servers never load client sound classes. */
final class TransformerAudioHooks {
    private TransformerAudioHooks(){}
    private static Consumer<IedDeviceBlockEntity> clientTick=view->{};
    static void install(Consumer<IedDeviceBlockEntity> callback){clientTick=callback;}
    static void tick(IedDeviceBlockEntity view){clientTick.accept(view);}
}
