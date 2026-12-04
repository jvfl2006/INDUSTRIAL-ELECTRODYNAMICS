package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import io.github.jvfl2006.industrialelectrodynamics.IndustrialElectrodynamics;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.Comparator;
import java.util.Locale;

/** Isolated in-world acceptance path; does not touch the legacy equipment or cable graph. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeGridRuntime {
    private NativeGridRuntime(){}
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e){
        if(e.phase==TickEvent.Phase.END&&e.level instanceof ServerLevel level&&level.getServer().isSameThread()){
            var data=NativeGridSavedData.open(level);data.step();
            if(data.available())NativeCableNetwork.sync(level,data.grid());
        }
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("iednative").requires(s->s.hasPermission(2))
            .then(Commands.literal("bench").then(Commands.argument("metres",IntegerArgumentType.integer(1,50000))
                .then(Commands.literal("ac").executes(c->bench(c.getSource(),IntegerArgumentType.getInteger(c,"metres"),true)))
                .then(Commands.literal("dc").executes(c->bench(c.getSource(),IntegerArgumentType.getInteger(c,"metres"),false)))))
            .then(Commands.literal("status").executes(c->status(c.getSource())))
            .then(Commands.literal("clear").executes(c->{
                var data=NativeGridSavedData.open(c.getSource().getLevel());
                if(!data.available()){c.getSource().sendFailure(Component.literal("Native grid quarantined or suspended"));return 0;}
                data.replace(new NativeGrid());c.getSource().sendSuccess(()->Component.literal("Native test grid cleared. Legacy circuits untouched."),false);return 1;
            })));
    }
    private static int bench(net.minecraft.commands.CommandSourceStack s,int metres,boolean ac){
        var data=NativeGridSavedData.open(s.getLevel());
        if(!data.available()){s.sendFailure(Component.literal("Native grid unavailable"));return 0;}
        try{
            // Transactional install: invalid coordinates cannot leave a half-built circuit.
            var copy=NativeGridCodec.read(NativeGridCodec.write(data.grid()));var p=s.getPosition();
            var b=NativeBench.install(copy,new CableGeometry.Point(Math.floor(p.x)+.5,Math.floor(p.y)+4,Math.floor(p.z)+.5),metres,ac);
            data.replace(copy);
            s.sendSuccess(()->Component.literal(String.format(Locale.ROOT,"Native test: %d individual cables; far end x=%.1f y=%.1f z=%.1f; load %s. No chunks forced.",b.cables().size(),b.end().x(),b.end().y(),b.end().z(),b.load())),false);
            return 1;
        }catch(IllegalArgumentException ex){s.sendFailure(Component.literal("Native grid: "+ex.getMessage()));return 0;}
    }
    private static int status(net.minecraft.commands.CommandSourceStack s){
        var data=NativeGridSavedData.open(s.getLevel());
        if(!data.available()){s.sendFailure(Component.literal("Native grid unavailable"));return 0;}
        var g=data.grid();var p=s.getPosition();var here=new CableGeometry.Point(p.x,p.y,p.z);
        s.sendSuccess(()->Component.literal(String.format(Locale.ROOT,"Native grid: %d terminals, %d cables, %d sources, %d loads",g.terminals().size(),g.cables().size(),g.sources().size(),g.loads().size())),false);
        g.loads().stream().min(Comparator.comparingDouble(r->g.terminal(r.a()).orElseThrow().point().distance(here))).ifPresent(r->{
            var reading=g.reading(r.id());
            s.sendSuccess(()->Component.literal(reading.map(v->String.format(Locale.ROOT,"Nearest load %s: %.5f V RMS, %.5f A RMS, %.5f W",r.id(),v.rmsVoltage(),v.rmsCurrent(),v.watts())).orElse("No completed solver tick")),false);
        });return 1;
    }
}
