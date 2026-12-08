package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

/** Does not read or write world circuits, chunks, or saved data. */
final class EmbeddedSolverCommands {
    private EmbeddedSolverCommands() {}

    static LiteralArgumentBuilder<CommandSourceStack> tree() {
        return Commands.literal("engine").requires(s -> s.hasPermission(2))
            .then(Commands.literal("world").then(Commands.literal("status").executes(c->{c.getSource().sendSuccess(()->Component.literal(NativeAuthorityRuntime.status(c.getSource().getLevel())),false);return 1;})))
            .then(Commands.literal("recover").then(Commands.literal("confirm").executes(c->{
                try{String result=NativeAuthorityRuntime.recoverNonConvergence(c.getSource().getLevel());
                    c.getSource().sendSuccess(()->Component.literal(result),false);return 1;
                }catch(RuntimeException ex){c.getSource().sendFailure(Component.literal("IED: "+ex.getMessage()));return 0;}
            })))
            .then(Commands.literal("live").executes(c->{c.getSource().sendSuccess(()->Component.literal(NativeAuthorityRuntime.status(c.getSource().getLevel())),false);return 1;}))
            .executes(c -> {
                c.getSource().sendSuccess(() -> Component.literal(
                    "IED native Java MNA. Use /ied api engine test for isolated numerical diagnostic."), false);
                return 1;
            }).then(Commands.literal("test").executes(c -> {
                try {
                    var r = EmbeddedSolverProbe.run();
                    String message = String.format(Locale.ROOT,
                        "IED isolated engine: %s | V=%.9f (expected %.9f) | I=%.9f A (expected %.9f) | converged=%s",
                        r.passed() ? "PASS" : "FAIL", r.voltage(), r.expectedVoltage(),
                        r.current(), r.expectedCurrent(), r.converged());
                    if (!r.passed()) {
                        c.getSource().sendFailure(Component.literal(message));
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Component.literal(message), false);
                    return 1;
                } catch (LinkageError | RuntimeException e) {
                    LoggerFactory.getLogger(EmbeddedSolverCommands.class).error("Isolated IED engine diagnostic failed", e);
                    c.getSource().sendFailure(Component.literal("IED isolated engine failed: " + e.getClass().getSimpleName() + "; see server log."));
                    return 0;
                }
            }));
    }
}
