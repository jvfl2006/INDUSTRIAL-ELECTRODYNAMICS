package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.world.level.storage.LevelResource;

final class ElectricalDiagnosticCommand {
    private ElectricalDiagnosticCommand(){}
    static LiteralArgumentBuilder<CommandSourceStack> tree(){
        return Commands.literal("diagnose").requires(s->s.hasPermission(2)).executes(c->run(c.getSource()))
                .then(recordTree());
    }
    private static LiteralArgumentBuilder<CommandSourceStack> recordTree(){
        var root=Commands.literal("record").executes(c->record(c.getSource(),ElectricalDiagnosticObserver.Scope.ALL,10));
        for(var scope:ElectricalDiagnosticObserver.Scope.values()){
            final var selected=scope;
            root.then(Commands.literal(scope.name().toLowerCase(java.util.Locale.ROOT))
                    .executes(c->record(c.getSource(),selected,10))
                    .then(Commands.argument("seconds",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,180))
                            .executes(c->record(c.getSource(),selected,
                                    com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"seconds")))));
        }
        return root;
    }
    private static int record(CommandSourceStack source,ElectricalDiagnosticObserver.Scope scope,int seconds){
        var level=source.getLevel();
        var grid=NativeAuthorityRuntime.active(level);
        boolean needElectrical=scope==ElectricalDiagnosticObserver.Scope.ELECTRICAL;
        boolean traceNativeGrid=scope!=ElectricalDiagnosticObserver.Scope.STEAM;
        boolean gridReady=grid!=null&&!grid.status().faulted();
        if(scope==ElectricalDiagnosticObserver.Scope.ELECTRICAL&&!gridReady){
            source.sendFailure(Component.literal("IED native electrical grid unavailable"));return 0;
        }
        if(gridReady&&grid.timelineActive()){
            source.sendFailure(Component.literal("IED electrical recording already active"));return 0;
        }
        if(ElectricalDiagnosticObserver.isRunning(level)){
            source.sendFailure(Component.literal("IED recording already active in this dimension"));return 0;
        }
        try{
            var dir=level.getServer().getWorldPath(LevelResource.ROOT).resolve("ied-diagnostics");
            Files.createDirectories(dir);
            var file=Files.createTempFile(dir,"timeline-"+scope.name().toLowerCase(java.util.Locale.ROOT)+"-"+level.getGameTime()+"-",".txt.gz");
            var recorder=new ElectricalTimeline(file,status->{
                level.getServer().execute(()->{
                    var msg=Component.literal("IED timeline: "+status+" ");
                    msg.append(Component.literal("[COPY FILE PATH]").withStyle(s->s.withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD,file.toAbsolutePath().toString()))));
                    source.sendSuccess(()->msg,false);
                });
            },seconds*20);
            boolean gridClock=traceNativeGrid&&gridReady;
            recorder.line("UTC "+Instant.now()+" dimension="+level.dimension().location()+" game_tick="+level.getGameTime()
                    +" scope="+scope+" seconds="+seconds+" grid_clock="+gridClock);
            recorder.line("FLUID records show Forge capability calls at Leviathan ports; external HBM source withdrawals are not observable here.");
            recorder.line("MASS ledger uses grade-equivalent units; internal turbine expansion is audited separately from external transfers.");
            if(gridClock){
                recorder.line("INITIAL SNAPSHOT BEGIN");
                try{recorder.line(grid.diagnosticReport());}catch(RuntimeException e){recorder.line("INITIAL SNAPSHOT ERROR "+e);}
                recorder.line("INITIAL SNAPSHOT END");
            }else if(traceNativeGrid)recorder.line("NATIVE_GRID_UNAVAILABLE: continuing Leviathan subsystem trace");
            if(gridClock)grid.startTimeline(recorder);
            ElectricalDiagnosticObserver.begin(level,recorder,scope,gridClock);
            source.sendSuccess(()->Component.literal("IED recording "+scope.name().toLowerCase(java.util.Locale.ROOT)
                    +" started: "+seconds+" seconds ("+(seconds*20)+" ticks). File: "+file.getFileName()),false);
            return 1;
        }catch(java.io.IOException|RuntimeException ex){
            source.sendFailure(Component.literal("IED cannot start recording: "+ex));return 0;
        }
    }
    private static int run(CommandSourceStack source){
        var level=source.getLevel();
        var out=new StringBuilder("IED ELECTRICAL DIAGNOSTIC\n");
        out.append("UTC ").append(Instant.now()).append("\nDimension ").append(level.dimension().location())
            .append("\nGame tick ").append(level.getGameTime()).append("\nPlayer position ").append(source.getPosition())
            .append("\nBackend ").append(ElectricalReadBackend.name(level)).append("\nAuthority ").append(NativeAuthorityRuntime.status(level)).append("\n");
        try{
            var grid=NativeAuthorityRuntime.active(level);
            out.append(grid==null?"Native graph unavailable\n":grid.diagnosticReport());
        }catch(RuntimeException ex){out.append("GRAPH DIAGNOSTIC ERROR ").append(ex).append("\n");}
        try{
            var events=RuntimeTelemetry.events(level);
            out.append("\nEVENT JOURNAL enabled=").append(events.enabled()).append(" discarded=").append(events.discarded()).append("\n");
            for(var e:events.events())out.append(e).append("\n");
        }catch(RuntimeException ex){out.append("EVENT DIAGNOSTIC ERROR ").append(ex).append("\n");}
        String report=out.toString();
        try{
            var dir=level.getServer().getWorldPath(LevelResource.ROOT).resolve("ied-diagnostics");
            Files.createDirectories(dir);
            var file=Files.createTempFile(dir,"electrical-"+level.getGameTime()+"-",".txt");
            Files.writeString(file,report,StandardCharsets.UTF_8);
            var msg=Component.literal("IED diagnostic: "+file.getFileName()+" | "+report.length()+" characters. ");
            String copy=report.length()<=16000?report:file.toAbsolutePath().toString();
            msg.append(Component.literal(report.length()<=16000?"[COPY REPORT]":"[COPY FILE PATH]").withStyle(s->s.withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD,copy)).withUnderlined(true)));
            source.sendSuccess(()->msg,false);
            return 1;
        }catch(java.io.IOException ex){
            source.sendFailure(Component.literal("IED could not save report: "+ex));
            if(report.length()<=16000)source.sendSuccess(()->Component.literal("[COPY DIAGNOSTIC]").withStyle(s->s.withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD,report))),false);
            else com.mojang.logging.LogUtils.getLogger().error("IED diagnostic report:\n{}",report);
            return 0;
        }
    }
}
