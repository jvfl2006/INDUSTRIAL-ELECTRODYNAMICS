package io.github.jvfl2006.industrialelectrodynamics;
import static org.junit.jupiter.api.Assertions.*;
final class ComparativeAuthorityDriver {
    private final NativeAuthoritySavedData a;
    private final ComparativeAuthorityBenchmarkTest.Fixture f;
    ComparativeAuthorityDriver(NativeAuthoritySavedData a,ComparativeAuthorityBenchmarkTest.Fixture f){this.a=a;this.f=f;}
    long interval(long tick){
        long start=System.nanoTime();assertTrue(a.advance(tick,128,true),a::failure);ComparativeAuthorityBenchmarkTest.read(a,f);return System.nanoTime()-start;
    }
    void phase(long tick,int phase){if(phase==1)interval(tick);}
    long forcedWaits(){return -1;}
    void drain(){}
}
