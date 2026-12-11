package io.github.jvfl2006.industrialelectrodynamics;
/** Pure retry policy shared by every continuous industrial audio source. */
final class AudioLoopRecovery {
    private AudioLoopRecovery(){}
    static boolean restart(boolean stopped,boolean engineActive,long age){
        return stopped||!engineActive&&age>=20;
    }
}
