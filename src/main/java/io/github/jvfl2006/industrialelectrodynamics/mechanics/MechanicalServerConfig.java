package io.github.jvfl2006.industrialelectrodynamics.mechanics;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.CreateStressCalibration;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
/** Server-authoritative calibration for the optional Create bridge. */
public final class MechanicalServerConfig {
    private static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.DoubleValue SCALE;
    static{
        var b=new ForgeConfigSpec.Builder();
        SCALE=b.comment("Create is dimensionless. Multiply the legacy SI torque-per-impact convention by this factor.",
            "Applies equally to torque supply, stress demand and motor output. 1 restores the legacy calibration.")
            .defineInRange("createTorqueScale",CreateStressCalibration.DEFAULT_INDUSTRIAL_SCALE,.000001,1000000);
        SPEC=b.build();
    }
    private MechanicalServerConfig(){}
    public static void register(){ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER,SPEC,"ied-mechanical-server.toml");}
    public static double createTorqueScale(){return SPEC.isLoaded()?SCALE.get():CreateStressCalibration.DEFAULT_INDUSTRIAL_SCALE;}
}
