package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.Kind;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.State;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import java.util.*;

/** Four-terminal passive transformer. A bounded rectangular magnetic path is assembled by the player. */
public final class TransformerEntity extends ElectricBlockEntity {
    private record Layout(int width,int height,int primary,int secondary,int perimeter){}
    private Layout formed, savedLayout;
    private String diagnosis="No adjacent magnetic core";
    private boolean pendingReload;
    private int primarySetting,secondarySetting,age;
    private volatile SignalSampler.Snapshot primaryReading,secondaryReading;
    private volatile double magEnergy;
    public TransformerEntity(BlockPos p,BlockState s){super(LabRegistry.TRANSFORMER_ENTITY.get(),p,s);}
    boolean modular(){return ((TransformerBlock)getBlockState().getBlock()).modular;}
    int primarySetting(){return primarySetting>0?primarySetting:modular()?100:200;}
    int secondarySetting(){return secondarySetting>0?secondarySetting:100;}
    TransformerDesign design(){
        if(!modular())return TransformerDesign.compact(primarySetting(),secondarySetting());
        Layout f=formed;return f==null?null:TransformerDesign.modular(f.primary*primarySetting(),f.secondary*secondarySetting(),f.perimeter);
    }
    boolean wired(){return getElectricBehaviour()!=null&&getElectricBehaviour().getConnections().values().stream().anyMatch(s->!s.isEmpty());}
    public void configure(double p,double s){
        int limit=modular()?200:800;
        if(!Double.isFinite(p)||!Double.isFinite(s)||p!=(int)p||s!=(int)s||p<10||s<10||p>limit||s>limit||wired()||magEnergy>1e-5)throw new IllegalArgumentException("Disconnect and discharge before changing turns");
        primarySetting=(int)p;secondarySetting=(int)s;rebuild();setChanged();
    }
    private void rebuild(){primaryReading=null;secondaryReading=null;magEnergy=0;if(getElectricBehaviour()!=null)getElectricBehaviour().rebuildCircuit(false);}
    @Override public boolean isNoisy(){return false;}
    @Override public void tick(){
        super.tick();
        if(level==null||level.isClientSide)return;
        if(pendingReload){pendingReload=false;if(!modular()){rebuild();return;}}
        if(!modular())return;
        if(++age%10==0){
            Layout next=scan();
            // Restore a saved, unchanged structure after validating its loaded blocks.
            // Newly changed structures may form only with all cables detached.
            if(formed==null&&next!=null&&Objects.equals(savedLayout,next)){
                formed=next;savedLayout=null;rebuild();setChanged();
            }else if(!Objects.equals(formed,next)){
                if(formed!=null||!wired()){
                    formed=wired()?null:next;savedLayout=null;rebuild();setChanged();
                }
            }
        }
    }
    private BlockState state(BlockPos p){return level!=null&&level.hasChunkAt(p)?level.getBlockState(p):null;}
    private boolean core(BlockPos p){var s=state(p);return s!=null&&s.getBlock() instanceof MagneticCoreBlock;}
    private boolean magnetic(BlockPos p){var s=state(p);return s!=null&&IndustrialPartBlock.magnetic(s);}
    private Layout fail(String reason,BlockPos at){diagnosis=reason+" @ "+at.toShortString();return null;}
    private Layout scan(){
        BlockPos start=null;
        for(Direction dir:Direction.values()){
            var p=worldPosition.relative(dir);
            if(magnetic(p)){if(start!=null)return fail("More than one adjacent core segment",p);start=p;}
        }
        if(start==null)return fail("No adjacent core",worldPosition);
        Set<BlockPos> ring=new HashSet<>();ArrayDeque<BlockPos> queue=new ArrayDeque<>();queue.add(start);ring.add(start);
        int pc=0,sc=0,minX=start.getX(),maxX=minX,minY=start.getY(),maxY=minY,minZ=start.getZ(),maxZ=minZ;
        while(!queue.isEmpty()){
            BlockPos p=queue.removeFirst();var st=state(p);if(st==null)return fail("Chunk not loaded",p);
            int k=IndustrialPartBlock.winding(st);if(k==1)pc++;else if(k==2)sc++;
            minX=Math.min(minX,p.getX());maxX=Math.max(maxX,p.getX());
            minY=Math.min(minY,p.getY());maxY=Math.max(maxY,p.getY());
            minZ=Math.min(minZ,p.getZ());maxZ=Math.max(maxZ,p.getZ());
            int neighbors=0;boolean up=false,down=false;
            for(Direction dir:Direction.values()){
                BlockPos q=p.relative(dir);var s=state(q);if(s==null)return fail("Chunk not loaded",q);
                if(s.getBlock() instanceof TransformerBlock b&&b.modular&&!q.equals(worldPosition))return fail("Second controller",q);
                if(IndustrialPartBlock.magnetic(s)){
                    neighbors++;if(dir==Direction.UP)up=true;if(dir==Direction.DOWN)down=true;
                    if(ring.add(q)){if(ring.size()>124)return fail("Core exceeds 124 segments",q);queue.add(q);}
                }
            }
            if(neighbors!=2)return fail(neighbors<2?"Open magnetic path":"Magnetic branch / junction",p);
            if(k!=0&&!(up&&down))return fail("Winding must surround a vertical leg",p);
        }
        int w=Math.max(maxX-minX,maxZ-minZ)+1,h=maxY-minY+1;
        if(w<3||h<3||w>32||h>32||((maxX!=minX)&&(maxZ!=minZ)))return fail("Expected a vertical planar rectangle (3-32)",start);
        if(ring.size()!=2*(w+h)-4)return fail("Nonrectangular core",start);
        for(BlockPos p:ring){
            int u=maxX!=minX?p.getX()-minX:p.getZ()-minZ,y=p.getY()-minY;
            if(u!=0&&u!=w-1&&y!=0&&y!=h-1)return fail("Core not on rectangle perimeter",p);
        }
        if(pc==0||sc==0)return fail("Missing primary or secondary winding",start);
        diagnosis="Closed magnetic path / "+ring.size()+" segments";
        return new Layout(w,h,pc,sc,ring.size());
    }
    @Override public void buildCircuit(CircuitBuilder b){
        b.setTerminalCount(4);var d=design();if(d==null)return;
        var p1=b.terminalNode(0);var p2=b.terminalNode(1);var s1=b.terminalNode(2);var s2=b.terminalNode(3);
        var pi=b.addInternalNode();var si=b.addInternalNode();
        b.add(new Port(d.primaryLeakage(),d.primaryR(),p1,pi,p1,p2,true));
        b.add(new Port(d.secondaryLeakage(),d.secondaryR(),s1,si,s1,s2,false));
        // A finite magnetizing branch makes steady DC transformation vanish in the linear limit.
        b.add(new TrapezoidalReactiveWire(Kind.INDUCTOR,d.magnetizing(),.001,State.ZERO,pi,p2,!modular()){
            @Override protected void onSolved(double v,double i,double dt,State s){magEnergy=ReactiveCompanion.energy(Kind.INDUCTOR,d.magnetizing(),s);}
        });
        // Power Grid's passive MNA transformer coupling transfers load current to the primary.
        b.couple((float)d.ratio(),.001f,pi,p2,si,s2);
    }
    private final class Port extends TrapezoidalReactiveWire {
        private final IElectricNode pos,neg;private final boolean primary;
        private SignalSampler sampler=new SignalSampler();
        Port(double l,double r,IElectricNode a,IElectricNode b,IElectricNode pos,IElectricNode neg,boolean primary){
            super(Kind.INDUCTOR,l,r,State.ZERO,a,b,!TransformerEntity.this.modular());this.pos=pos;this.neg=neg;this.primary=primary;
        }
        @Override protected void onSolved(double v,double i,double dt,State s){
            double oriented=getNode1()==pos?i:-i;
            var snap=sampler.add(pos.getVoltage()-neg.getVoltage(),primary?oriented:-oriented,dt);
            if(snap!=null){if(primary)primaryReading=snap;else secondaryReading=snap;}
        }
        @Override protected void onInvalid(){sampler=new SignalSampler();if(primary)primaryReading=null;else secondaryReading=null;}
    }
    @Override protected void read(CompoundTag t,boolean client){
        super.read(t,client);var tag=t.getCompound("IEDTransformer");int p=tag.getInt("p"),s=tag.getInt("s"),max=modular()?200:800;
        if(p>=10&&p<=max)primarySetting=p;if(s>=10&&s<=max)secondarySetting=s;
        if(!client){
            pendingReload=true;
            if(modular()&&tag.contains("w")){
                int w=tag.getInt("w"),h=tag.getInt("h"),pc=tag.getInt("pc"),sc=tag.getInt("sc");
                if(w>=3&&w<=32&&h>=3&&h<=32&&pc>=1&&sc>=1&&pc<=2*(h-2)&&sc<=2*(h-2)&&pc+sc<=2*(h-2))
                    savedLayout=new Layout(w,h,pc,sc,2*(w+h)-4);
            }
        }
    }
    @Override protected void write(CompoundTag t,boolean client){
        super.write(t,client);var tag=new CompoundTag();tag.putInt("p",primarySetting());tag.putInt("s",secondarySetting());Layout f=formed!=null?formed:savedLayout;
        if(f!=null){tag.putInt("w",f.width);tag.putInt("h",f.height);tag.putInt("pc",f.primary);tag.putInt("sc",f.secondary);}
        t.put("IEDTransformer",tag);
    }
    private static void reading(CompoundTag t,String k,SignalSampler.Snapshot s){
        if(s==null)return;var r=s.reading();t.putBoolean(k+"measured",true);t.putDouble(k+"v",r.rmsVolts());t.putDouble(k+"i",r.rmsAmps());t.putDouble(k+"p",r.activeWatts());t.putDouble(k+"s",r.apparentVA());t.putDouble(k+"pf",r.powerFactor());t.putDouble(k+"f",s.frequency());
    }
    public CompoundTag panelData(){
        var t=new CompoundTag();t.putString("kind","transformer");t.putString("diagnosis",diagnosis);t.putBoolean("modular",modular());t.putBoolean("wired",wired());
        t.putInt("p",primarySetting());t.putInt("s",secondarySetting());Layout f=formed;
        if(f!=null){t.putInt("width",f.width);t.putInt("height",f.height);t.putInt("pc",f.primary);t.putInt("sc",f.secondary);}
        var d=design();t.putBoolean("formed",d!=null);
        if(d!=null){t.putInt("np",d.primaryTurns());t.putInt("ns",d.secondaryTurns());t.putDouble("area",d.area());t.putDouble("lm",d.magnetizing());t.putDouble("rp",d.primaryR());t.putDouble("rs",d.secondaryR());}
        t.putDouble("energy",magEnergy);reading(t,"p",primaryReading);reading(t,"s",secondaryReading);return t;
    }
}
