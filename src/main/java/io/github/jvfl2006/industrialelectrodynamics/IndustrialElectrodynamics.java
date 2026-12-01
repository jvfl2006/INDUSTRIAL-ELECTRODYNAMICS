package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

@Mod(IndustrialElectrodynamics.MOD_ID)
public final class IndustrialElectrodynamics {
    public static final String MOD_ID = "industrialelectrodynamics";
    private static final Logger LOGGER = LogUtils.getLogger();

    public IndustrialElectrodynamics() {
        LOGGER.info("Industrial Electrodynamics 0.0.1: foundation loaded; no electrical network modifications active");
    }
}
