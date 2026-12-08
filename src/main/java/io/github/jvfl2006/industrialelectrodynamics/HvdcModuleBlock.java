package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
final class HvdcModuleBlock extends Block {
    enum Role {
        VALVE("hvdc_valve_module"),CAPACITOR("hvdc_link_capacitor"),COOLER("hvdc_cooling_skid"),
        AC_BAY("hvdc_ac_bay"),DC_BAY("hvdc_dc_bay"),FILTER("hvdc_filter_module"),REACTOR("hvdc_reactor_module"),TRANSFORMER("hvdc_converter_transformer");
        final String id;Role(String id){this.id=id;}
    }
    final Role role;
    HvdcModuleBlock(Properties p,Role role){super(p);this.role=role;}
    @Override public PushReaction getPistonPushReaction(BlockState s){return PushReaction.BLOCK;}
}
