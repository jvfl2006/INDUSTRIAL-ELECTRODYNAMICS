package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentSourceModel;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

/** Loaded block view of a native source/load/terminal. Chunk unload is NOT deletion. */
final class NativeDeviceEntity extends BlockEntity {
    private UUID identity=UUID.randomUUID();
    NativeDeviceEntity(BlockPos p,BlockState s){super(NativeRegistry.DEVICE.get(),p,s);}
    NativeDeviceBlock.Kind kind(){return ((NativeDeviceBlock)getBlockState().getBlock()).kind;}
    UUID terminal(int i){
        if(i<0||i>=kind().terminals)throw new IllegalArgumentException("Terminal index");
        return UUID.nameUUIDFromBytes((identity+":"+i).getBytes(StandardCharsets.UTF_8));
    }
    private CableGeometry.Point point(int i){
        return new CableGeometry.Point(worldPosition.getX()+(kind().terminals==1?.5:i==0?.75:.25),worldPosition.getY()+1.125,worldPosition.getZ()+.5);
    }
    @Override public void load(CompoundTag t){super.load(t);if(t.hasUUID("NativeIdentity"))identity=t.getUUID("NativeIdentity");}
    @Override protected void saveAdditional(CompoundTag t){super.saveAdditional(t);t.putUUID("NativeIdentity",identity);}
    @Override public void onLoad(){
        super.onLoad();
        if(level instanceof ServerLevel l&&l.getServer().isSameThread()){
            try{ensureRegistered();}catch(IllegalStateException ex){com.mojang.logging.LogUtils.getLogger().warn("Native device registration rejected at {}",worldPosition,ex);}
        }
    }
    void ensureRegistered(){
        if(!(level instanceof ServerLevel l))return;
        var data=NativeGridSavedData.open(l);var g=data.grid();boolean changed=false;
        // A structure clone must never claim the original device's remote terminals.
        for(int i=0;i<kind().terminals;i++){
            var t=g.terminal(terminal(i));
            if(t.isPresent()&&!t.get().point().equals(point(i))){identity=UUID.randomUUID();changed=true;break;}
        }
        for(int i=0;i<kind().terminals;i++){
            var id=terminal(i);
            if(g.terminal(id).isEmpty()){g.addTerminal(new NativeGrid.Terminal(id,point(i)));changed=true;}
        }
        if(kind()==NativeDeviceBlock.Kind.SOURCE&&g.sources().stream().noneMatch(s->s.id().equals(identity))){
            var model=new PersistentSourceModel();
            model.configure(new SourceSettings(true,0,240,60,0,.1,100));
            g.addSource(new NativeGrid.Source(identity,terminal(0),terminal(1),model.snapshot()));changed=true;
        }else if(kind()==NativeDeviceBlock.Kind.LOAD&&g.loads().stream().noneMatch(r->r.id().equals(identity))){
            g.addLoad(new NativeGrid.Load(identity,terminal(0),terminal(1),100));changed=true;
        }
        if(changed){setChanged();data.setDirty();}
    }
    void destroy(){
        if(!(level instanceof ServerLevel l))return;
        var data=NativeGridSavedData.open(l);
        if(!data.available())return;
        var g=data.grid();
        for(int i=0;i<kind().terminals;i++){
            var id=terminal(i);var expected=point(i);
            if(g.terminal(id).map(t->t.point().equals(expected)).orElse(false))g.removeTerminal(id);
        }
        data.setDirty();
    }
    void toggle(){
        if(!(level instanceof ServerLevel l))return;
        var data=NativeGridSavedData.open(l);var g=data.grid();
        g.sources().stream().filter(s->s.id().equals(identity)).findFirst().ifPresent(s->{
            var old=s.state().settings();g.configureSource(identity,old.withEnabled(!old.enabled()));data.setDirty();
        });
    }
    String report(){
        if(!(level instanceof ServerLevel l))return "Native device";
        var g=NativeGridSavedData.open(l).grid();
        if(kind()==NativeDeviceBlock.Kind.JUNCTION)return "Native junction; one terminal";
        return g.reading(identity).map(r->String.format(Locale.ROOT,"%s: %.4f V RMS | %.4f A RMS | %.4f W",kind().id,r.rmsVoltage(),r.rmsCurrent(),r.watts())).orElse("No completed solver tick");
    }
}
