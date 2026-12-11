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
            .then(Commands.literal("record").executes(c->record(c.getSource())));
    }
    private static int record(CommandSourceStack source){
        var level=source.getLevel();
        var grid=NativeAuthorityRuntime.active(level);
        if(grid==null||grid.status().faulted()){source.sendFailure(Component.literal("IED native grid unavailable"));return 0;}
        if(grid.timelineActive()){source.sendFailure(Component.literal("IED recording already active"));return 0;}
        try{
            var dir=level.getServer().getWorldPath(LevelResource.ROOT).resolve("ied-diagnostics");
            Files.createDirectories(dir);
            var file=Files.createTempFile(dir,"timeline-"+level.getGameTime()+"-",".txt.gz");
            var recorder=new ElectricalTimeline(file,status->{
                var msg=Component.literal("IED timeline: "+status+" ");
                msg.append(Component.literal("[COPY FILE PATH]").withStyle(s->s.withUnderlined(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD,file.toAbsolutePath().toString()))));
                source.sendSuccess(()->msg,false);
            });
            grid.startTimeline(recorder);
            recorder.line("UTC "+Instant.now()+" dimension="+level.dimension().location()+" game_tick="+level.getGameTime());
            recorder.line("INITIAL SNAPSHOT BEGIN");
            try{recorder.line(grid.diagnosticReport());}catch(RuntimeException e){recorder.line("INITIAL SNAPSHOT ERROR "+e);}
            recorder.line("INITIAL SNAPSHOT END");
            source.sendSuccess(()->Component.literal("IED recording started: 200 simulation ticks. Keep the circuit unchanged and wait for the completion message."),false);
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
