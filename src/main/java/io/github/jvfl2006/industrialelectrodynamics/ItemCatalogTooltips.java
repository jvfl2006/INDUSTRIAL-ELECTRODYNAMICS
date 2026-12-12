package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.battery.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.List;
import java.text.NumberFormat;
import java.util.Locale;

/** Presentation only. No changes to item identity, NBT, or electrical behavior.
 * Preserve existing item-specific tooltip lines and player-assigned names. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class ItemCatalogTooltips {
    private static final String KEY="ied.catalog.";
    private ItemCatalogTooltips(){}
    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event){
        var stack=event.getItemStack();var id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        if(!id.getNamespace().equals(IndustrialElectrodynamics.MOD_ID))return;
        var name=id.getPath();var section=CreativeCatalog.section(name);if(section==null)return;
        var lines=event.getToolTip();if(lines.isEmpty())return;
        IedClientSettings.noteGuide(name);
        if(!stack.hasCustomHoverName())lines.set(0,lines.get(0).copy().withStyle(s->s.withColor(section.color)));
        var info=new java.util.ArrayList<Component>();
        info.add(Component.translatable("itemGroup."+IndustrialElectrodynamics.MOD_ID+"."+section.id).withStyle(s->s.withColor(section.color)));
        if(CreativeCatalog.retired(name))info.add(Component.translatable(KEY+"legacy").withStyle(ChatFormatting.RED));
        var cls=EducationGuide.acClass(name);
        if(cls!=null)info.add(Component.translatable("ied.education.class",cls.label).withStyle(s->s.withColor(cls.color)));
        else if(name.contains("battery")||name.contains("charger")||name.contains("source")||name.startsWith("generator_ac_pickup")||name.contains("supervisor"))
            info.add(Component.translatable("ied.education.variable").withStyle(ChatFormatting.GRAY));
        boolean advanced=Screen.hasShiftDown()&&Screen.hasControlDown()||!Screen.hasShiftDown()&&IedClientSettings.education()==IedClientSettings.Education.ADVANCED;
        boolean detailed=!advanced&&(Screen.hasShiftDown()||IedClientSettings.education()==IedClientSettings.Education.FULL);
        if(detailed)info.add(Component.translatable("ied.education.what").withStyle(ChatFormatting.GOLD));
        wrapped(info,Component.translatable(KEY+name+".description"),ChatFormatting.GRAY);
        if(advanced){
            info.add(Component.translatable("ied.education.specifications").withStyle(ChatFormatting.GOLD));
            specifications(name,info);
            info.add(Component.translatable(KEY+"game").withStyle(ChatFormatting.DARK_GRAY));
        }else if(detailed){
            String guide=EducationGuide.key(name);
            int maxLines=Math.max(6,(net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledHeight()-55)/10);
            if(guide!=null)for(String field:EducationGuide.FIELDS){
                var part=new java.util.ArrayList<Component>();
                part.add(Component.translatable("ied.education."+field).withStyle(ChatFormatting.GOLD));
                wrapped(part,Component.translatable(guide+field),ChatFormatting.GRAY);
                if(info.size()+part.size()+2>maxLines)break;
                info.addAll(part);
            }
            wrapped(info,Component.translatable("ied.education.manual",Component.translatable("item.industrialelectrodynamics.handbook_"+CreativeCatalog.handbookSection(section).id)),ChatFormatting.YELLOW);
            info.add(Component.translatable("ied.education.control").withStyle(ChatFormatting.DARK_GRAY));
        }else info.add(Component.translatable(KEY+"hold").withStyle(ChatFormatting.DARK_GRAY));
        if(EducationGuide.key(name)!=null)info.add(Component.translatable("ied.settings.guide_hint",IedClientSettings.GUIDE.getTranslatedKeyMessage()).withStyle(ChatFormatting.YELLOW));
        lines.addAll(1,info);
    }
    private static void wrapped(List<Component> out,Component content,ChatFormatting color){
        var mc=net.minecraft.client.Minecraft.getInstance();int width=Math.max(70,Math.min(340,mc.getWindow().getGuiScaledWidth()-24));
        StringBuilder line=new StringBuilder();
        for(String word:content.getString().split("\\s+")){
            String next=line.length()==0?word:line+" "+word;
            if(line.length()>0&&mc.font.width(next)>width){out.add(Component.literal(line.toString()).withStyle(color));line.setLength(0);}
            if(line.length()>0)line.append(' ');line.append(word);
        }
        if(line.length()>0)out.add(Component.literal(line.toString()).withStyle(color));
    }
    private static String n(double value){
        String code=IedClientSettings.localeCode();
        var format=NumberFormat.getNumberInstance(code.equals("pt_br")?Locale.forLanguageTag("pt-BR"):Locale.US);
        format.setMaximumFractionDigits(6);return format.format(value);
    }
    private static void line(List<Component> out,String key,Object... args){out.add(Component.translatable(KEY+key,args).withStyle(ChatFormatting.AQUA));}
    private static void dim(List<Component> out,int w,int h,int d){line(out,"dimensions",w,h,d);}
    private static void terminals(List<Component> out,int count){line(out,"terminals",count);}
    private static void cell(List<Component> out,BatteryChemistry c){
        line(out,"cell",n(c.nominalV/c.series),n(c.ah/c.parallel));
        line(out,"cell_limits",n(c.chargeV/c.series),n(c.cutV/c.series));line(out,"cell_reference",c.reference);
        var size=CellPackDesign.cellSize(c);line(out,"cell_size",n(size.x()*1000),n(size.y()*1000),n(size.z()*1000));
    }
    static void specifications(String id,List<Component> out){
        for(var k:GridKind.values())if(k.id.equals(id)){
            line(out,"grid",n(k.voltage),n(k.rating));line(out,"resistance",n(k.resistance));terminals(out,k.terminals);
            if(k.switching&&!k.pilot())out.add(Component.translatable("ied.education.open_peak",EngineeringDisplay.quantity(k.electricalClass.withstandPeak,"V")).withStyle(ChatFormatting.AQUA));
            var layout=LargeEquipmentLayout.of(k);if(layout!=null)dim(out,layout.width,layout.height,layout.depth);return;
        }
        for(var k:LabKind.values())if(k.id.equals(id)){
            if(k.luminaire()){var r=k.resistor;line(out,"urban_lamp_spec",n(r.volts()),n(r.watts()),n(r.amps()));line(out,"urban_light_spec",UrbanLighting.kelvin(k),UrbanLighting.maximum(k));line(out,"urban_projection_range",UrbanLightProjection.range(k));line(out,"urban_lamp_equivalent",n(r.defaultOhms()),n(r.failureC()));terminals(out,2);return;}
            if(k.recorder())line(out,"experimental_recorder_range",n(k.defaultValue),n(k.defaultResistance));
            if(k.resistive()){var r=k.resistor;line(out,"resistor",n(r.minOhms()),n(r.maxOhms()),n(r.watts()));line(out,"resistor_limits",n(r.volts()),n(r.amps()),n(r.failureC()));}
            if(k.constructedBattery()){
                var box=k.cellBattery()?k.cellEnclosure():LeadAcidDesign.Case.byId(id);
                dim(out,box.width,box.height,box.depth);line(out,"pack");
                if(k.cellBattery()){cell(out,k.cellChemistry());line(out,"pack_bus");}else line(out,"lead_cell");
                terminals(out,2);
            }else if(k.passive()||k.resistive()||k.meter())terminals(out,2);
            return;
        }
        for(var k:CableProfile.values())if(k.id.equals(id)){
            line(out,"cable",n(k.nominalAmps),n(k.maxSpan));
            if(k.legacy())line(out,"legacy_r",n(k.legacyResistancePerItem));else line(out,"cable_r",n(k.resistance(1,20)*1000));
            line(out,k.insulated?"cable_insulated":"cable_bare",n(k.insulationTemperature));return;
        }
        for(var k:BatteryChemistry.values())if(k!=BatteryChemistry.LEAD_AGM&&id.equals("sealed_cell_"+k.name().toLowerCase(Locale.ROOT))){cell(out,k);return;}
        for(var k:ConverterKind.values())if(k.id.equals(id)){
            if(k.advanced()){
                line(out,"converter",n(k.acRating),n(k.dcRating));line(out,"converter_current",n(k.amps),n(k.watts));
                if(k.extendedLab())line(out,"extended_lab");
                if(k.twelvePulse())line(out,"secondary",n(k.secondaryRating()));
                if(k.mode!=ConverterKind.Mode.RECTIFY)line(out,"frequency");
            }else line(out,k.inverter?"legacy_inverter":"legacy_rectifier",n(k.amps));
            terminals(out,k.terminals());var layout=CabinetLayout.of(k);if(layout!=null)dim(out,layout.width,layout.height,layout.depth);return;
        }
        for(var k:HvdcRating.values())if(k.id.equals(id)){
            line(out,"hvdc",n(k.ac),n(k.dc));line(out,"converter_current",n(k.amps),n(k.watts));line(out,"hvdc_modules",k.valves(),k.capacitors(),k.coolers);line(out,"hvdc_other");terminals(out,5);return;
        }
        for(var k:ProtectionKind.values())if(k.id.equals(id)){
            if(k==ProtectionKind.SURGE)line(out,"spd");else if(k==ProtectionKind.SYNC)line(out,"sync");else line(out,"protection",k.poles,n(k.rating));
            terminals(out,k.terminals());var layout=CabinetLayout.of(k);if(layout!=null)dim(out,layout.width,layout.height,layout.depth);return;
        }
        for(var k:PhaseKind.values())if(k.id.equals(id)){terminals(out,k.count);var layout=CabinetLayout.of(k);if(layout!=null)dim(out,layout.width,layout.height,layout.depth);return;}
        for(var r:UrbanPoleTransformer.Rating.values())if(r.id.equals(id)){line(out,"urban_tx_spec",n(13800),n(r.phases==1?220:380),n(r.va/1000.0),r.phases);line(out,"urban_tx_current",n(r.primaryA()),n(r.secondaryA()));terminals(out,r.ports());return;}
        switch(id){
            case "urban_distribution_board"->{line(out,"urban_board_spec",UrbanDistributionBoard.CIRCUITS,16);line(out,"urban_board_links",UrbanDistributionBoard.RADIUS,UrbanDistributionBoard.MAX_LAMPS);terminals(out,UrbanDistributionBoard.PORTS);}
            case "urban_energy_bridge"->{line(out,"urban_fe_spec",n(UrbanEnergyBridge.VOLTS),n(UrbanEnergyBridge.MAX_FE_TICK));line(out,"urban_fe_buffer",n(UrbanEnergyBridge.CAPACITY),n(UrbanEnergyBridge.EFF*100));terminals(out,2);}
            case "urban_concrete_pole","urban_wood_pole","urban_crossarm","urban_street_bracket","urban_transformer_bracket"->{line(out,"urban_structural");terminals(out,0);}
            case "programmable_source"->{line(out,"source");line(out,"source_r");terminals(out,2);}
            case "lead_acid_charger"->{line(out,"charger_input",n(LeadChargerControl.MIN_INPUT_V),n(LeadChargerControl.MAX_INPUT_V),n(LeadChargerControl.MAX_INPUT_A));line(out,"charger_output",n(LeadChargerControl.MAX_OUTPUT_V),n(LeadChargerControl.MAX_OUTPUT_A));terminals(out,4);}
            case "cell_charger_bench","cell_charger_industrial"->{var r=id.endsWith("bench")?CellChargerModel.Rating.BENCH:CellChargerModel.Rating.INDUSTRIAL;line(out,"charger_input",n(r.inMin),n(r.inMax),n(r.inA));line(out,"charger_output",n(r.outV),n(r.outA));line(out,"power",n(r.watts));terminals(out,4);}
            case "uhv_core_pack"->line(out,"core_pack_game");
            case "dm300"->{line(out,"dm300");line(out,"dm300_modes");}
            case "mechanical_governor"->line(out,"speed");
            case "mechanical_test_drive"->line(out,"drive");
            case "mechanical_dynamometer"->line(out,"brake");
            case "mechanical_gearbox"->line(out,"gearbox");
            case "generator_ac_pickup_single","generator_ac_pickup_star","generator_ac_pickup_delta"->{line(out,"collector");line(out,"collector_limit");terminals(out,id.endsWith("single")?2:id.endsWith("star")?4:3);}
            case "generator_commutator","generator_vertical_commutator","generator_winding"->terminals(out,2);
            default->{if(CreativeCatalog.section(id)==CreativeCatalog.Section.TOOLS&&!java.util.Set.of("wire_cutters","hot_stick","protection_link").contains(id))line(out,"ppe");}
        }
    }
}
