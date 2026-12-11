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
    private static final IndustrialAudioLoops<Long,Sustain> roars=new IndustrialAudioLoops<>(false);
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
        Sustain(SoundEvent event,Vec3 p,float level){super(event,SoundSource.BLOCKS,RNG);looping=true;delay=0;attenuation=Attenuation.LINEAR;pitch=1;update(p,level);volume=level;}
        void update(Vec3 p,float level){x=p.x;y=p.y;z=p.z;target=level;}
        @Override public boolean canStartSilent(){return true;}
        @Override public void tick(){volume+=(target-volume)*(target>volume?.85f:.45f);}
    }
    static void reset(ClientLevel next){
        if(world==next)return;
        var manager=Minecraft.getInstance().getSoundManager();for(var s:shots)manager.stop(s.sound());shots.clear();tracks.clear();loops.clear();roars.clear();ArcPriorityMixer.reset();world=next;clock=0;
    }
    static void accept(LabNetwork.Arc packet){
        var mc=Minecraft.getInstance();reset(mc.level);if(world==null||!Double.isFinite(packet.joules())||packet.joules()<=0)return;
        if(tracks.size()>=MAX_TRACKS&&!tracks.containsKey(packet.key())){
            var victim=tracks.values().stream().min(Comparator.comparingLong(t->t.lastPacket)).orElseThrow();tracks.remove(victim.key);loops.remove(victim.key);roars.remove(victim.key);
        }
        var t=tracks.computeIfAbsent(packet.key(),k->new Track(k,clock));
        if(ArcAudioProfile.thunderOnset(t.lastPacket,clock)){t.pending=true;t.peak=0;t.consecutive=0;t.tail=false;}
        if(t.lastPacket!=clock)t.consecutive++;
        t.latest=t.lastPacket==clock?Math.max(t.latest,packet.joules()):packet.joules();
        t.peak=Math.max(t.peak,packet.joules());t.lastPacket=clock;t.a=packet.a();t.b=packet.b();
    }
    static void tick(){
        var mc=Minecraft.getInstance();reset(mc.level);if(world==null||mc.player==null||mc.isPaused())return;clock++;
        var manager=mc.getSoundManager();var listener=mc.player.position();
        if(!IndustrialAudioLoops.enabled(SoundSource.BLOCKS)){
            for(var s:shots)manager.stop(s.sound());shots.clear();loops.clear();roars.clear();tracks.clear();ArcPriorityMixer.tick(0);return;
        }
        for(int i=shots.size()-1;i>=0;i--){
            var s=shots.get(i);long age=clock-s.start();
            if(age>=40){manager.stop(s.sound());shots.remove(i);}
            else if(age>=2&&!manager.isActive(s.sound())){
                if(s.retry()&&age==2){manager.play(s.sound());shots.set(i,new Shot(s.sound(),clock,s.importance(),false));}
                else shots.remove(i);
            }
        }
        var ranked=new ArrayList<>(tracks.values());ranked.sort(Comparator.comparingDouble((Track q)->ArcAudioProfile.scale(q.a.distanceTo(q.b),q.latest)*ArcAudioProfile.spatial(q.position(listener).distanceTo(listener))).reversed());
        float duck=0;int attacks=0,bodies=0,tails=0;var desired=new HashSet<Long>();var heavy=new HashSet<Long>();
        for(var t:ranked){
            long age=clock-t.lastPacket;Vec3 p=t.position(listener);double dist=p.distanceTo(listener),len=t.a.distanceTo(t.b);
            float scale=ArcAudioProfile.scale(len,t.latest),spark=ArcAudioProfile.spark(len),plasma=ArcAudioProfile.plasma(len),roar=ArcAudioProfile.roar(len,t.latest);
            float score=scale*ArcAudioProfile.spatial(dist),gain=IedClientSettings.audioGain();
            if(age<=6)duck=Math.max(duck,ArcAudioProfile.threat(len,t.latest,dist)*gain*mc.options.getSoundSourceVolume(SoundSource.BLOCKS));
            if(age<=3&&dist<96&&t.pending&&ArcAudioProfile.canStrike(t.lastStrike,clock)){
                if(spark>.01f&&dist<20&&attacks<3){
                    burst(ElectricalSounds.ARC_SNAP.get(),p,ArcAudioProfile.limit((.20f+.65f*scale)*spark*gain,attacks+1),.95f+RNG.nextFloat()*.10f,score,false);attacks++;
                }
                float impact=ArcAudioProfile.smooth(.09,.65,len)*(.35f+.65f*scale);
                if(impact>.015f&&bodies<2){
                    burst(ElectricalSounds.ARC_IMPACT.get(),p,ArcAudioProfile.limit(impact*gain,bodies+1),.97f+RNG.nextFloat()*.06f,score,true);bodies++;
                    duck=Math.max(duck,ArcAudioProfile.spatial(dist)*gain*mc.options.getSoundSourceVolume(SoundSource.BLOCKS)*ArcAudioProfile.smooth(.10,.75,len));
                }
                t.pending=false;t.lastStrike=clock;
            }
            // Start on the first packet, bridge packet gaps, then fade out.
            // Continuous equal-power spectral crossfade, no 2m category switch.
            if(age<=7&&dist<96&&plasma>.001f&&desired.size()<MAX_LOOPS){
                float life=1-ArcAudioProfile.smooth(3,7,age);
                float common=ArcAudioProfile.limit((.64f+.36f*scale)*plasma*gain*life,desired.size()+1);
                float base=common*(float)Math.sqrt(1-roar),deep=common*(float)Math.sqrt(roar);
                desired.add(t.key);
                var s=loops.ensure(t.key,()->new Sustain(ElectricalSounds.ARC_SUSTAIN.get(),p,base));if(s!=null)s.update(p,base);
                if(roar>.001f||roars.get(t.key)!=null){heavy.add(t.key);var h=roars.ensure(t.key,()->new Sustain(ElectricalSounds.ARC_ROAR.get(),p,deep));if(h!=null)h.update(p,deep);}
            }
            if(age==7&&!t.tail&&dist<96&&tails<2){
                float tail=ArcAudioProfile.smooth(.16,1.0,len)*(.10f+.25f*ArcAudioProfile.scale(len,t.peak))*gain;
                if(tail>.01f){burst(ElectricalSounds.ARC_TAIL.get(),p,ArcAudioProfile.limit(tail,tails+1),1,score,false);tails++;}t.tail=true;
            }
        }
        loops.retain(desired);roars.retain(heavy);tracks.values().removeIf(t->clock-t.lastPacket>12);
        ArcPriorityMixer.tick(duck);
    }
    private static void burst(SoundEvent event,Vec3 p,float volume,float pitch,float importance,boolean retry){
        if(volume<=.001f)return;var manager=Minecraft.getInstance().getSoundManager();
        if(shots.size()>=MAX_SHOTS){var weakest=shots.stream().min(Comparator.comparingDouble(Shot::importance)).orElseThrow();
            if(weakest.importance()>=importance)return;manager.stop(weakest.sound());shots.remove(weakest);}
        var s=new Burst(event,p,volume,pitch);manager.play(s);shots.add(new Shot(s,clock,importance,retry&&importance>.40f));
    }
}
