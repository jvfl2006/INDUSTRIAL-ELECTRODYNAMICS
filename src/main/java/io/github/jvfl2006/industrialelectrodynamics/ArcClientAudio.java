package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
/** Bounded spatial scene independent of the rendered afterimage. */
final class ArcClientAudio {
    private static final int MAX_TRACKS=96,MAX_SHOTS=16,MAX_LOOPS=6;
    private static final Map<Long,Track> tracks=new LinkedHashMap<>();
    private static final IndustrialAudioLoops<Long,Sustain> loops=new IndustrialAudioLoops<>(false);
    private static final List<Shot> shots=new ArrayList<>();
    private static ClientLevel world;
    private static long clock;
    private static final RandomSource RNG=RandomSource.create();
    private static final class Track {
        final long key;long lastPacket,lastStrike=Long.MIN_VALUE/2;
        Vec3 a,b;double latest,peak;int consecutive;boolean pending,tail;
        Track(long key,long now){this.key=key;lastPacket=now-10;}
        Vec3 position(Vec3 listener){var axis=b.subtract(a);double u=axis.lengthSqr()<1e-12?0:Math.max(0,Math.min(1,listener.subtract(a).dot(axis)/axis.lengthSqr()));return a.add(axis.scale(u));}
    }
    private record Shot(AbstractSoundInstance sound,long start,float importance,boolean retry){}
    private static final class Burst extends AbstractSoundInstance {
        Burst(SoundEvent event,Vec3 p,float gain,float rate){super(event,SoundSource.BLOCKS,RNG);volume=gain;pitch=rate;x=p.x;y=p.y;z=p.z;looping=false;delay=0;attenuation=Attenuation.LINEAR;}
    }
    private static final class Sustain extends AbstractTickableSoundInstance {
        float target;
        Sustain(Vec3 p,float level){super(ElectricalSounds.ARC_SUSTAIN.get(),SoundSource.BLOCKS,RNG);looping=true;delay=0;attenuation=Attenuation.LINEAR;pitch=.92f+RNG.nextFloat()*.16f;update(p,level);volume=level;}
        void update(Vec3 p,float level){x=p.x;y=p.y;z=p.z;target=level;}
        @Override public boolean canStartSilent(){return true;}
        @Override public void tick(){volume+=(target-volume)*.40f;}
    }
    static void reset(ClientLevel next){
        if(world==next)return;
        var manager=Minecraft.getInstance().getSoundManager();for(var s:shots)manager.stop(s.sound());shots.clear();tracks.clear();loops.clear();ArcPriorityMixer.reset();world=next;clock=0;
    }
    static void accept(LabNetwork.Arc packet){
        var mc=Minecraft.getInstance();reset(mc.level);if(world==null||!Double.isFinite(packet.joules())||packet.joules()<=0)return;
        if(tracks.size()>=MAX_TRACKS&&!tracks.containsKey(packet.key())){
            var victim=tracks.values().stream().min(Comparator.comparingLong(t->t.lastPacket)).orElseThrow();tracks.remove(victim.key);loops.remove(victim.key);
        }
        var t=tracks.computeIfAbsent(packet.key(),k->new Track(k,clock));
        if(ArcAudioProfile.onset(t.lastPacket,clock)){t.pending=true;t.peak=0;t.consecutive=0;t.tail=false;}
        if(t.lastPacket!=clock)t.consecutive++;
        t.latest=t.lastPacket==clock?Math.max(t.latest,packet.joules()):packet.joules();
        t.peak=Math.max(t.peak,packet.joules());t.lastPacket=clock;t.a=packet.a();t.b=packet.b();
    }
    static void tick(){
        var mc=Minecraft.getInstance();reset(mc.level);if(world==null||mc.player==null||mc.isPaused())return;clock++;
        var manager=mc.getSoundManager();var listener=mc.player.position();
        if(!IndustrialAudioLoops.enabled(SoundSource.BLOCKS)){
            for(var s:shots)manager.stop(s.sound());shots.clear();loops.clear();tracks.clear();ArcPriorityMixer.tick(0);return;
        }
        for(int i=shots.size()-1;i>=0;i--){
            var s=shots.get(i);long age=clock-s.start();
            if(age>=40){manager.stop(s.sound());shots.remove(i);}
            else if(age>=2&&!manager.isActive(s.sound())){
                if(s.retry()&&age==2){manager.play(s.sound());shots.set(i,new Shot(s.sound(),clock,s.importance(),false));}
                else shots.remove(i);
            }
        }
        var ranked=new ArrayList<>(tracks.values());ranked.sort(Comparator.comparingDouble((Track q)->ArcAudioProfile.score(q.latest,q.position(listener).distanceTo(listener))).reversed());
        float duck=0;int attacks=0,bodies=0,tails=0;var desired=new HashSet<Long>();
        for(var t:ranked){
            long age=clock-t.lastPacket;Vec3 p=t.position(listener);double dist=p.distanceTo(listener);
            float level=ArcAudioProfile.strength(t.latest),score=level*ArcAudioProfile.near(dist);
            if(age<=3)duck=Math.max(duck,ArcAudioProfile.duckTarget(t.latest,dist)*IedClientSettings.audioGain());
            if(age<=2&&dist<32&&t.pending&&ArcAudioProfile.canStrike(t.lastStrike,clock)&&attacks<3){
                float snap=ArcAudioProfile.limit((.11f+.78f*level)*IedClientSettings.audioGain(),attacks+1);
                burst(ElectricalSounds.ARC_SNAP.get(),p,snap,.94f+RNG.nextFloat()*.12f,score,true);attacks++;t.pending=false;t.lastStrike=clock;
                if(level>=.43f&&bodies<2){
                    burst(ElectricalSounds.ARC_IMPACT.get(),p,ArcAudioProfile.limit((.18f+.63f*level)*IedClientSettings.audioGain(),bodies+1),.90f+RNG.nextFloat()*.16f,score,true);bodies++;
                }
            }else if(age<=2&&dist>=32&&dist<48&&level>=.43f&&t.pending&&bodies<2&&ArcAudioProfile.canStrike(t.lastStrike,clock)){
                burst(ElectricalSounds.ARC_IMPACT.get(),p,ArcAudioProfile.limit((.18f+.63f*level)*IedClientSettings.audioGain(),bodies+1),.85f+RNG.nextFloat()*.12f,score,false);bodies++;t.pending=false;t.lastStrike=clock;
            }
            if(age<=2&&t.consecutive>=2&&dist<32&&desired.size()<MAX_LOOPS){
                desired.add(t.key);float gain=ArcAudioProfile.limit((.12f+.60f*level)*IedClientSettings.audioGain(),desired.size());
                var sound=loops.ensure(t.key,()->new Sustain(p,gain));if(sound!=null)sound.update(p,gain);
            }
            if(age==3&&!t.tail&&ArcAudioProfile.strength(t.peak)>=.45f&&dist<48&&tails<2){
                burst(ElectricalSounds.ARC_TAIL.get(),p,ArcAudioProfile.limit((.13f+.32f*ArcAudioProfile.strength(t.peak))*IedClientSettings.audioGain(),tails+1),.90f+RNG.nextFloat()*.14f,score,false);tails++;t.tail=true;
            }
        }
        loops.retain(desired);tracks.values().removeIf(t->clock-t.lastPacket>8);
        ArcPriorityMixer.tick(duck);
    }
    private static void burst(SoundEvent event,Vec3 p,float volume,float pitch,float importance,boolean retry){
        if(volume<=.001f)return;var manager=Minecraft.getInstance().getSoundManager();
        if(shots.size()>=MAX_SHOTS){var weakest=shots.stream().min(Comparator.comparingDouble(Shot::importance)).orElseThrow();
            if(weakest.importance()>=importance)return;manager.stop(weakest.sound());shots.remove(weakest);}
        var s=new Burst(event,p,volume,pitch);manager.play(s);shots.add(new Shot(s,clock,importance,retry&&importance>.40f));
    }
}
