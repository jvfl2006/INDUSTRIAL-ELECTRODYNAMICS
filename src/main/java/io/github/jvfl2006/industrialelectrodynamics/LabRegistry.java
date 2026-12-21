package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.core.registries.Registries;

public final class LabRegistry {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, IndustrialElectrodynamics.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, IndustrialElectrodynamics.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, IndustrialElectrodynamics.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, IndustrialElectrodynamics.MOD_ID);
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsDataCableBlock> ICS_DATA_CABLE = BLOCKS.register("ics_data_cable",
            () -> new io.github.jvfl2006.industrialelectrodynamics.ics.IcsDataCableBlock(BlockBehaviour.Properties.of().strength(1.5f).noOcclusion()));
    public static final RegistryObject<Item> ICS_DATA_CABLE_ITEM = ITEMS.register("ics_data_cable",
            () -> new BlockItem(ICS_DATA_CABLE.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ICS_MONITOR = BLOCKS.register("ics_monitor",
            () -> new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.MONITOR));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ICS_GAUGE = BLOCKS.register("ics_gauge",
            () -> new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.GAUGE));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ICS_INDICATOR = BLOCKS.register("ics_indicator",
            () -> new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.INDICATOR));
    public static final RegistryObject<Item> ICS_INDICATOR_ITEM = ITEMS.register("ics_indicator", () -> new BlockItem(ICS_INDICATOR.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ICS_NUMITRON = BLOCKS.register("ics_numitron",
            () -> new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.NUMITRON));
    public static final RegistryObject<Item> ICS_NUMITRON_ITEM = ITEMS.register("ics_numitron", () -> new BlockItem(ICS_NUMITRON.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ICS_GRAPH = BLOCKS.register("ics_graph",
            () -> new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.GRAPH));
    public static final RegistryObject<Item> ICS_GRAPH_ITEM = ITEMS.register("ics_graph", () -> new BlockItem(ICS_GRAPH.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ICS_BUTTON = BLOCKS.register("ics_button",
            () -> new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.BUTTON));
    public static final RegistryObject<Item> ICS_BUTTON_ITEM = ITEMS.register("ics_button", () -> new BlockItem(ICS_BUTTON.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ICS_RADIO = BLOCKS.register("ics_radio",
            () -> new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.RADIO));
    public static final RegistryObject<Item> ICS_RADIO_ITEM = ITEMS.register("ics_radio", () -> new BlockItem(ICS_RADIO.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ICS_MATRIX = BLOCKS.register("ics_matrix",
            () -> new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(4).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.MATRIX));
    public static final RegistryObject<Item> ICS_MATRIX_ITEM = ITEMS.register("ics_matrix", () -> new BlockItem(ICS_MATRIX.get(),new Item.Properties()));
    public static final RegistryObject<Item> ICS_MONITOR_ITEM = ITEMS.register("ics_monitor", () -> new BlockItem(ICS_MONITOR.get(),new Item.Properties()));
    public static final RegistryObject<Item> ICS_GAUGE_ITEM = ITEMS.register("ics_gauge", () -> new BlockItem(ICS_GAUGE.get(),new Item.Properties()));
    // Independent IED ROR variants; unimplemented roles are deliberately inert.
    public static final RegistryObject<Block> ROR_TRANSMITTER=BLOCKS.register("ror_transmitter",()->new io.github.jvfl2006.industrialelectrodynamics.ics.RorInputBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.RorInputBlock.Role.TRANSMITTER));
    public static final RegistryObject<Item> ROR_TRANSMITTER_ITEM=ITEMS.register("ror_transmitter",()->new BlockItem(ROR_TRANSMITTER.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ROR_RECEIVER=BLOCKS.register("ror_receiver",()->new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.RADIO));
    public static final RegistryObject<Item> ROR_RECEIVER_ITEM=ITEMS.register("ror_receiver",()->new BlockItem(ROR_RECEIVER.get(),new Item.Properties()));
    public static final RegistryObject<Block> ROR_READER=BLOCKS.register("ror_reader",()->new Block(BlockBehaviour.Properties.of().strength(3).noOcclusion()));
    public static final RegistryObject<Item> ROR_READER_ITEM=ITEMS.register("ror_reader",()->new BlockItem(ROR_READER.get(),new Item.Properties()));
    public static final RegistryObject<Block> ROR_CONTROLLER=BLOCKS.register("ror_controller",()->new Block(BlockBehaviour.Properties.of().strength(3).noOcclusion()));
    public static final RegistryObject<Item> ROR_CONTROLLER_ITEM=ITEMS.register("ror_controller",()->new BlockItem(ROR_CONTROLLER.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ROR_LOGIC=BLOCKS.register("ror_logic",()->new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.INDICATOR));
    public static final RegistryObject<Item> ROR_LOGIC_ITEM=ITEMS.register("ror_logic",()->new BlockItem(ROR_LOGIC.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ROR_COUNTER=BLOCKS.register("ror_counter",()->new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.NUMITRON));
    public static final RegistryObject<Item> ROR_COUNTER_ITEM=ITEMS.register("ror_counter",()->new BlockItem(ROR_COUNTER.get(),new Item.Properties()));
    public static final RegistryObject<Block> ROR_BLANK_PANEL=BLOCKS.register("ror_blank_panel",()->new Block(BlockBehaviour.Properties.of().strength(3).noOcclusion()));
    public static final RegistryObject<Item> ROR_BLANK_PANEL_ITEM=ITEMS.register("ror_blank_panel",()->new BlockItem(ROR_BLANK_PANEL.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ROR_GAUGE=BLOCKS.register("ror_gauge",()->new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.GAUGE));
    public static final RegistryObject<Item> ROR_GAUGE_ITEM=ITEMS.register("ror_gauge",()->new BlockItem(ROR_GAUGE.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ROR_GRAPH=BLOCKS.register("ror_graph",()->new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.GRAPH));
    public static final RegistryObject<Item> ROR_GRAPH_ITEM=ITEMS.register("ror_graph",()->new BlockItem(ROR_GRAPH.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ROR_NUMITRON=BLOCKS.register("ror_numitron",()->new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.NUMITRON));
    public static final RegistryObject<Item> ROR_NUMITRON_ITEM=ITEMS.register("ror_numitron",()->new BlockItem(ROR_NUMITRON.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ROR_INDICATOR=BLOCKS.register("ror_indicator",()->new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.INDICATOR));
    public static final RegistryObject<Item> ROR_INDICATOR_ITEM=ITEMS.register("ror_indicator",()->new BlockItem(ROR_INDICATOR.get(),new Item.Properties()));
    public static final RegistryObject<Block> ROR_KEYPAD=BLOCKS.register("ror_keypad",()->new io.github.jvfl2006.industrialelectrodynamics.ics.RorInputBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.RorInputBlock.Role.KEYPAD));
    public static final RegistryObject<Item> ROR_KEYPAD_ITEM=ITEMS.register("ror_keypad",()->new BlockItem(ROR_KEYPAD.get(),new Item.Properties()));
    public static final RegistryObject<Block> ROR_LEVER=BLOCKS.register("ror_lever",()->new io.github.jvfl2006.industrialelectrodynamics.ics.RorInputBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.RorInputBlock.Role.LEVER));
    public static final RegistryObject<Item> ROR_LEVER_ITEM=ITEMS.register("ror_lever",()->new BlockItem(ROR_LEVER.get(),new Item.Properties()));
    public static final RegistryObject<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock> ROR_DISPLAY=BLOCKS.register("ror_display",()->new io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock.Form.MONITOR));
    public static final RegistryObject<Item> ROR_DISPLAY_ITEM=ITEMS.register("ror_display",()->new BlockItem(ROR_DISPLAY.get(),new Item.Properties()));
    public static final RegistryObject<Item> UNIVERSAL_LINK_TOOL=ITEMS.register("universal_link_tool",()->new UniversalLinkItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> ROR_DESIGNATOR=ITEMS.register("ror_designator",()->new UniversalLinkItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> ROR_PAGER=ITEMS.register("ror_pager",()->new UniversalLinkItem(new Item.Properties().stacksTo(1),true));
    public static final RegistryObject<Block> ROR_TELEX=BLOCKS.register("ror_telex",()->new Block(BlockBehaviour.Properties.of().strength(3).noOcclusion()));
    public static final RegistryObject<Item> ROR_TELEX_ITEM=ITEMS.register("ror_telex",()->new BlockItem(ROR_TELEX.get(),new Item.Properties()));
    public static final RegistryObject<Block> ROR_AUTOCAL=BLOCKS.register("ror_autocal",()->new Block(BlockBehaviour.Properties.of().strength(3).noOcclusion()));
    public static final RegistryObject<Item> ROR_AUTOCAL_ITEM=ITEMS.register("ror_autocal",()->new BlockItem(ROR_AUTOCAL.get(),new Item.Properties()));
    public static final RegistryObject<BlockEntityType<io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelEntity>> ICS_PANEL_ENTITY = ENTITIES.register("ics_panel",
            () -> BlockEntityType.Builder.of(io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelEntity::new,ICS_MONITOR.get(),ICS_GAUGE.get(),ICS_INDICATOR.get(),ICS_NUMITRON.get(),ICS_GRAPH.get(),ICS_BUTTON.get(),ICS_RADIO.get(),ICS_MATRIX.get(),ROR_RECEIVER.get(),ROR_GAUGE.get(),ROR_GRAPH.get(),ROR_NUMITRON.get(),ROR_INDICATOR.get(),ROR_DISPLAY.get(),ROR_COUNTER.get(),ROR_LOGIC.get()).build(null));
    public static final RegistryObject<IedDeviceBlock> SOURCE = BLOCKS.register("programmable_source",
            () -> SourceViewFactory.block(BlockBehaviour.Properties.of().strength(2).noOcclusion()));
    public static final RegistryObject<Item> SOURCE_ITEM = ITEMS.register("programmable_source", () -> new BlockItem(SOURCE.get(), new Item.Properties()));
    static final RegistryObject<NativeWideSourceBlock> WIDE_SOURCE=BLOCKS.register("wide_span_programmable_source",
            ()->new NativeWideSourceBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion()));
    static final RegistryObject<Item> WIDE_SOURCE_ITEM=ITEMS.register("wide_span_programmable_source",
            ()->new BlockItem(WIDE_SOURCE.get(),new Item.Properties()));
    public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> SOURCE_ENTITY = ENTITIES.register("programmable_source",
            () -> BlockEntityType.Builder.of(SourceViewFactory::entity, SOURCE.get(), WIDE_SOURCE.get()).build(null));
    public static final RegistryObject<IedDeviceBlock> LEAD_CHARGER=BLOCKS.register("lead_acid_charger",()->LeadChargerViewFactory.block(BlockBehaviour.Properties.of().strength(3).noOcclusion()));
    public static final RegistryObject<Item> LEAD_CHARGER_ITEM=ITEMS.register("lead_acid_charger",()->new BlockItem(LEAD_CHARGER.get(),new Item.Properties()));
    public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> LEAD_CHARGER_ENTITY=ENTITIES.register("lead_acid_charger",()->BlockEntityType.Builder.of(LeadChargerViewFactory::entity,LEAD_CHARGER.get()).build(null));
    public static final java.util.Map<CellChargerModel.Rating,RegistryObject<IedDeviceBlock>> CELL_CHARGERS=new java.util.EnumMap<>(CellChargerModel.Rating.class);
    static {for(var r:CellChargerModel.Rating.values()){
        String id="cell_charger_"+r.name().toLowerCase(java.util.Locale.ROOT);
        CELL_CHARGERS.put(r,BLOCKS.register(id,()->new NativeCellChargerBlock(BlockBehaviour.Properties.of().strength(4).noOcclusion(),r)));
        ITEMS.register(id,()->new BlockItem(CELL_CHARGERS.get(r).get(),new Item.Properties()));
    }}
    public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> CELL_CHARGER_ENTITY=ENTITIES.register("cell_charger",
        ()->BlockEntityType.Builder.<IedDeviceBlockEntity>of(NativeCellChargerEntity::new,CELL_CHARGERS.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    public static final java.util.Map<LabKind, RegistryObject<IedDeviceBlock>> DEVICES = new java.util.EnumMap<>(LabKind.class);
    public static final java.util.Map<LabKind, RegistryObject<Item>> DEVICE_ITEMS = new java.util.EnumMap<>(LabKind.class);
    static {
        for (LabKind kind : LabKind.values()) {
            DEVICES.put(kind, BLOCKS.register(kind.id, () -> LabDeviceViewFactory.block(kind)));
            DEVICE_ITEMS.put(kind, ITEMS.register(kind.id, () -> new BlockItem(DEVICES.get(kind).get(), kind.constructedBattery()?new Item.Properties().stacksTo(1):new Item.Properties())));
        }
    }
    public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> DEVICE_ENTITY = ENTITIES.register("laboratory_device",
            () -> BlockEntityType.Builder.of(LabDeviceViewFactory::entity, DEVICES.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    public static final RegistryObject<IedDeviceBlock> TRANSFORMER = BLOCKS.register("transformer_compact",
            () -> TransformerViewFactory.block(BlockBehaviour.Properties.of().strength(3).noOcclusion(), false));
    public static final RegistryObject<IedDeviceBlock> CONTROLLER = BLOCKS.register("transformer_controller",
            () -> TransformerViewFactory.block(BlockBehaviour.Properties.of().strength(3).noOcclusion(), true));
    public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> TRANSFORMER_ENTITY = ENTITIES.register("transformer",
            () -> BlockEntityType.Builder.of(TransformerViewFactory::entity, TRANSFORMER.get(), CONTROLLER.get()).build(null));
    static final RegistryObject<UrbanProjectedLightBlock> URBAN_PROJECTED_LIGHT=BLOCKS.register("urban_projected_light",()->new UrbanProjectedLightBlock(BlockBehaviour.Properties.of().noCollission().noOcclusion().replaceable().noLootTable().lightLevel(s->s.getValue(UrbanProjectedLightBlock.LEVEL))));
    static final RegistryObject<UrbanEnergyBridge.BlockView> URBAN_FE=BLOCKS.register("urban_energy_bridge",()->new UrbanEnergyBridge.BlockView(BlockBehaviour.Properties.of().strength(4).noOcclusion()));
    static final RegistryObject<Item> URBAN_FE_ITEM=ITEMS.register("urban_energy_bridge",()->new BlockItem(URBAN_FE.get(),new Item.Properties()));
    static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> URBAN_FE_ENTITY=ENTITIES.register("urban_energy_bridge",()->BlockEntityType.Builder.<IedDeviceBlockEntity>of(UrbanEnergyBridge.EntityView::new,URBAN_FE.get()).build(null));
    static final RegistryObject<UrbanDistributionBoard.BlockView> URBAN_BOARD=BLOCKS.register("urban_distribution_board",()->new UrbanDistributionBoard.BlockView(BlockBehaviour.Properties.of().strength(3).noOcclusion()));
    static final RegistryObject<Item> URBAN_BOARD_ITEM=ITEMS.register("urban_distribution_board",()->new BlockItem(URBAN_BOARD.get(),new Item.Properties()));
    static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> URBAN_BOARD_ENTITY=ENTITIES.register("urban_distribution_board",()->BlockEntityType.Builder.<IedDeviceBlockEntity>of(UrbanDistributionBoard.EntityView::new,URBAN_BOARD.get()).build(null));
    static final java.util.Map<UrbanPoleTransformer.Rating,RegistryObject<IedDeviceBlock>> URBAN_TRANSFORMERS=new java.util.EnumMap<>(UrbanPoleTransformer.Rating.class);
    static {for(var r:UrbanPoleTransformer.Rating.values()){
        URBAN_TRANSFORMERS.put(r,BLOCKS.register(r.id,()->new UrbanPoleTransformer.BlockView(BlockBehaviour.Properties.of().strength(4).noOcclusion(),r)));
        ITEMS.register(r.id,()->new BlockItem(URBAN_TRANSFORMERS.get(r).get(),new Item.Properties()));
    }}
    static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> URBAN_TRANSFORMER_ENTITY=ENTITIES.register("urban_pole_transformer",()->BlockEntityType.Builder.<IedDeviceBlockEntity>of(UrbanPoleTransformer.EntityView::new,URBAN_TRANSFORMERS.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    public static final java.util.Map<String,RegistryObject<Block>> PARTS = new java.util.LinkedHashMap<>();
    public static final java.util.Map<String,RegistryObject<Item>> INDUSTRIAL_ITEMS = new java.util.LinkedHashMap<>();
    static {
        INDUSTRIAL_ITEMS.put("transformer_compact", ITEMS.register("transformer_compact", () -> new BlockItem(TRANSFORMER.get(),new Item.Properties())));
        INDUSTRIAL_ITEMS.put("transformer_controller", ITEMS.register("transformer_controller", () -> new BlockItem(CONTROLLER.get(),new Item.Properties())));
        for(String id : new String[]{"urban_concrete_pole","urban_wood_pole","urban_crossarm","urban_street_bracket","urban_transformer_bracket"}){
            PARTS.put(id,BLOCKS.register(id,()->new UrbanPolePart(BlockBehaviour.Properties.of().strength(3).noOcclusion(),id)));
            INDUSTRIAL_ITEMS.put(id,ITEMS.register(id,()->new BlockItem(PARTS.get(id).get(),new Item.Properties())));
        }
        for(String id : new String[]{"conversion_operations_console","substation_operations_console","station_alarm_beacon","station_event_logger","three_phase_observation_panel","converter_pause_module","uhv_core_pack","uhv_magnetic_volume","uhv_winding_extension","uhv_thermal_service","uhv_tank_cladding","uhv_gantry_column","uhv_cooling_facade","uhv_service_deck","uhv_access_ladder","uhv_guarded_catwalk","module_core_straight","module_winding","module_secondary_winding","module_tank_panel","module_radiator","module_bushing","module_base","module_stator","module_rotor","module_bearing","module_busbar","module_frame"}) {
            PARTS.put(id,BLOCKS.register(id,()->id.equals("three_phase_observation_panel")?new ThreePhaseObservationBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion()):id.equals("converter_pause_module")?new ConverterPauseModuleBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion()):id.equals("station_event_logger")?new StationEventLoggerBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion()):id.equals("station_alarm_beacon")?new StationAlarmBeacon(BlockBehaviour.Properties.of().strength(3).noOcclusion().lightLevel(StationAlarmBeacon::light)):GameOperationsConsole.supports(id)?new GameOperationsConsole(BlockBehaviour.Properties.of().strength(3).noOcclusion(),id):id.equals("uhv_thermal_service")?new SupervisorServiceBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion()):(id.equals("uhv_core_pack")||id.equals("uhv_magnetic_volume")||id.equals("uhv_winding_extension"))?new UhvCorePackBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion()):id.equals("module_core_straight")?new MagneticCoreBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion()):(id.equals("module_bushing")||id.equals("module_busbar"))?TransformerConductorViewFactory.block(BlockBehaviour.Properties.of().strength(3).noOcclusion(),id.equals("module_bushing")):ServiceAccessBlock.supports(id)?new ServiceAccessBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),id):MonumentalDecorBlock.supports(id)?new MonumentalDecorBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),id):new IndustrialPartBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),id)));
            INDUSTRIAL_ITEMS.put(id,ITEMS.register(id,()->new BlockItem(PARTS.get(id).get(),new Item.Properties())));
        }
    }
    public static final RegistryObject<BlockEntityType<StationEventLoggerEntity>> STATION_EVENT_ENTITY=ENTITIES.register("station_event_logger",
      ()->BlockEntityType.Builder.of(StationEventLoggerEntity::new,PARTS.get("station_event_logger").get()).build(null));
    public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> TRANSFORMER_CONDUCTOR_ENTITY=ENTITIES.register("transformer_conductor",
      ()->BlockEntityType.Builder.of(TransformerConductorViewFactory::entity,PARTS.get("module_bushing").get(),PARTS.get("module_busbar").get()).build(null));
    public static final java.util.Map<GridKind,RegistryObject<IedDeviceBlock>> GRID=new java.util.EnumMap<>(GridKind.class);
    public static final java.util.Map<String,RegistryObject<Item>> GRID_ITEMS=new java.util.LinkedHashMap<>();
    public static final java.util.Map<String,RegistryObject<Block>> TOWER=new java.util.LinkedHashMap<>();
    public static final RegistryObject<Item> DM300=ITEMS.register("dm300",()->new DM300Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> PORTABLE_RADIO_REMOTE=ITEMS.register("portable_radio_remote",()->new PortableRadioItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> WIRE_CUTTERS=ITEMS.register("wire_cutters",()->new Item(new Item.Properties().durability(384)));
    public static final RegistryObject<Item> HOT_STICK=ITEMS.register("hot_stick",()->new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> INSULATING_SHIELD=ITEMS.register("insulating_shield",()->new Item(new Item.Properties().durability(240)));
    public static final RegistryObject<Item> INSULATING_GLOVES=ITEMS.register("insulating_gloves",()->new Item(new Item.Properties().durability(240)));
    public static final RegistryObject<Item> INSULATING_BOOTS=ITEMS.register("insulating_boots",()->new SafetyGear.Armor(net.minecraft.world.item.ArmorItem.Type.BOOTS));
    public static final RegistryObject<Item> ARC_HELMET=ITEMS.register("arc_helmet",()->new SafetyGear.Armor(net.minecraft.world.item.ArmorItem.Type.HELMET));
    public static final RegistryObject<Item> ARC_JACKET=ITEMS.register("arc_jacket",()->new SafetyGear.Armor(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE));
    public static final RegistryObject<Item> ARC_LEGGINGS=ITEMS.register("arc_leggings",()->new SafetyGear.Armor(net.minecraft.world.item.ArmorItem.Type.LEGGINGS));
    public static final RegistryObject<Item> FARADAY_HELMET=ITEMS.register("faraday_helmet",()->new SafetyGear.Armor(net.minecraft.world.item.ArmorItem.Type.HELMET));
    public static final RegistryObject<Item> FARADAY_JACKET=ITEMS.register("faraday_jacket",()->new SafetyGear.Armor(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE));
    public static final RegistryObject<Item> FARADAY_LEGGINGS=ITEMS.register("faraday_leggings",()->new SafetyGear.Armor(net.minecraft.world.item.ArmorItem.Type.LEGGINGS));
    public static final RegistryObject<Item> FARADAY_BOOTS=ITEMS.register("faraday_boots",()->new SafetyGear.Armor(net.minecraft.world.item.ArmorItem.Type.BOOTS));
    public static final RegistryObject<Item> PROTECTION_LINK=ITEMS.register("protection_link",()->new ProtectionLinkItem(new Item.Properties().stacksTo(1)));
    static {
        for(GridKind k:GridKind.values()){
            GRID.put(k,BLOCKS.register(k.id,()->GridViewFactory.block(BlockBehaviour.Properties.of().strength(4).noOcclusion(),k)));
            GRID_ITEMS.put(k.id,ITEMS.register(k.id,()->new BlockItem(GRID.get(k).get(),new Item.Properties())));
        }
        for(String id:new String[]{"tower_column","tower_crossarm","tower_brace","tower_foundation"}){
            TOWER.put(id,BLOCKS.register(id,()->new LargeTowerBlock(BlockBehaviour.Properties.of().strength(4).noOcclusion(),id)));
            GRID_ITEMS.put(id,ITEMS.register(id,()->new BlockItem(TOWER.get(id).get(),new Item.Properties())));
        }
        for(String id:new String[]{"overhead_aluminium","heavy_copper_cable","insulated_control_cable"})
            GRID_ITEMS.put(id,ITEMS.register(id,()->IedCableItemFactories.legacy(new Item.Properties(),id)));
        for(var profile:io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.values())
            if(!profile.legacy())GRID_ITEMS.put(profile.id,ITEMS.register(profile.id,()->IedCableItemFactories.industrial(new Item.Properties(),profile)));
    }
    static final java.util.Map<LargeEquipmentLayout,RegistryObject<IedLargeEquipmentSection>> LARGE_SECTIONS=new java.util.EnumMap<>(LargeEquipmentLayout.class);
    static {for(var k:LargeEquipmentLayout.values())if(k.cells()>1)LARGE_SECTIONS.put(k,BLOCKS.register(k.id+"_large_section",()->IedLargeEquipmentSection.createRegistered(BlockBehaviour.Properties.of().strength(4).noOcclusion().noLootTable().dynamicShape(),k)));}
    public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> GRID_ENTITY=ENTITIES.register("grid_device",
      ()->BlockEntityType.Builder.of(GridViewFactory::entity,GRID.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    public static final RegistryObject<IedDeviceBlock> LINKED_PRIMARY=BLOCKS.register("linked_primary_coil",()->WindingViewFactory.coil(BlockBehaviour.Properties.of().strength(3).noOcclusion(),false));
    public static final RegistryObject<IedDeviceBlock> LINKED_SECONDARY=BLOCKS.register("linked_secondary_coil",()->WindingViewFactory.coil(BlockBehaviour.Properties.of().strength(3).noOcclusion(),true));
    public static final RegistryObject<IedDeviceBlock> SUPERVISOR=BLOCKS.register("transformer_supervisor",()->WindingViewFactory.supervisor(BlockBehaviour.Properties.of().strength(3).noOcclusion()));
    public static final RegistryObject<IedDeviceBlock> HV_INDUSTRIAL_SUPERVISOR=BLOCKS.register("hv_industrial_supervisor",()->new NativeSupervisorBlock(BlockBehaviour.Properties.of().strength(4).noOcclusion()));
    public static final RegistryObject<IedDeviceBlock> EHV_INDUSTRIAL_SUPERVISOR=BLOCKS.register("ehv_industrial_supervisor",()->new NativeSupervisorBlock(BlockBehaviour.Properties.of().strength(4).noOcclusion()));
    public static final RegistryObject<IedDeviceBlock> UHV_SUPERVISOR=BLOCKS.register("uhv_supervisor",()->new NativeSupervisorBlock(BlockBehaviour.Properties.of().strength(4).noOcclusion()));
    public static final RegistryObject<IedDeviceBlock> EXPERIMENTAL_SUPERVISOR=BLOCKS.register("experimental_supervisor",()->new NativeSupervisorBlock(BlockBehaviour.Properties.of().strength(4).noOcclusion()));
    public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> COIL_ENTITY=ENTITIES.register("linked_coil",()->BlockEntityType.Builder.of(WindingViewFactory::coilEntity,LINKED_PRIMARY.get(),LINKED_SECONDARY.get()).build(null));
    public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> SUPERVISOR_ENTITY=ENTITIES.register("transformer_supervisor",()->BlockEntityType.Builder.of(WindingViewFactory::supervisorEntity,SUPERVISOR.get(),HV_INDUSTRIAL_SUPERVISOR.get(),EHV_INDUSTRIAL_SUPERVISOR.get(),UHV_SUPERVISOR.get(),EXPERIMENTAL_SUPERVISOR.get()).build(null));
    static {
      GRID_ITEMS.put("linked_primary_coil",ITEMS.register("linked_primary_coil",()->new BlockItem(LINKED_PRIMARY.get(),new Item.Properties())));
      GRID_ITEMS.put("linked_secondary_coil",ITEMS.register("linked_secondary_coil",()->new BlockItem(LINKED_SECONDARY.get(),new Item.Properties())));
      GRID_ITEMS.put("transformer_supervisor",ITEMS.register("transformer_supervisor",()->new BlockItem(SUPERVISOR.get(),new Item.Properties())));
      GRID_ITEMS.put("hv_industrial_supervisor",ITEMS.register("hv_industrial_supervisor",()->new BlockItem(HV_INDUSTRIAL_SUPERVISOR.get(),new Item.Properties())));
      GRID_ITEMS.put("ehv_industrial_supervisor",ITEMS.register("ehv_industrial_supervisor",()->new BlockItem(EHV_INDUSTRIAL_SUPERVISOR.get(),new Item.Properties())));
      GRID_ITEMS.put("uhv_supervisor",ITEMS.register("uhv_supervisor",()->new BlockItem(UHV_SUPERVISOR.get(),new Item.Properties())));
      GRID_ITEMS.put("experimental_supervisor",ITEMS.register("experimental_supervisor",()->new BlockItem(EXPERIMENTAL_SUPERVISOR.get(),new Item.Properties())));
    }
    public static boolean isIndustrialWire(ItemStack s){
      for(var profile:io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.values()){var item=GRID_ITEMS.get(profile.id);if(item.isPresent()&&s.is(item.get()))return true;}
      for(String id:new String[]{"overhead_aluminium","heavy_copper_cable","insulated_control_cable"})if(s.is(GRID_ITEMS.get(id).get()))return true;return false;
    }
    public static final java.util.Map<PhaseKind,RegistryObject<IedDeviceBlock>> PHASE=new java.util.EnumMap<>(PhaseKind.class);
    static {for(var k:PhaseKind.values()){PHASE.put(k,BLOCKS.register(k.id,()->CabinetViewFactory.block(k,BlockBehaviour.Properties.of().strength(4).noOcclusion())));GRID_ITEMS.put(k.id,ITEMS.register(k.id,()->new BlockItem(PHASE.get(k).get(),new Item.Properties())));}}
    public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> PHASE_ENTITY=ENTITIES.register("three_phase_device",()->BlockEntityType.Builder.of(CabinetViewFactory::phaseEntity,PHASE.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    static final java.util.Map<ConverterKind,RegistryObject<IedDeviceBlock>> CONVERTERS=new java.util.EnumMap<>(ConverterKind.class);
    static final java.util.Map<ConverterKind,RegistryObject<ConverterCabinetPart>> CONVERTER_PARTS=new java.util.EnumMap<>(ConverterKind.class);
    static {for(var k:ConverterKind.values()){
        CONVERTERS.put(k,BLOCKS.register(k.id,()->CabinetViewFactory.block(k,BlockBehaviour.Properties.of().strength(4).noOcclusion())));
        CONVERTER_PARTS.put(k,BLOCKS.register(k.id+"_cabinet",()->new ConverterCabinetPart(BlockBehaviour.Properties.of().strength(4).noOcclusion(),k)));
        GRID_ITEMS.put(k.id,ITEMS.register(k.id,()->new BlockItem(CONVERTERS.get(k).get(),new Item.Properties())));
    }}
    public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> CONVERTER_ENTITY=ENTITIES.register("power_converter",()->BlockEntityType.Builder.of(CabinetViewFactory::converterEntity,CONVERTERS.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    static final java.util.Map<ProtectionKind,RegistryObject<IedDeviceBlock>> PROTECTIONS=new java.util.EnumMap<>(ProtectionKind.class);
    static {for(var k:ProtectionKind.values()){
        PROTECTIONS.put(k,BLOCKS.register(k.id,()->CabinetViewFactory.block(k,BlockBehaviour.Properties.of().strength(3).noOcclusion())));
        GRID_ITEMS.put(k.id,ITEMS.register(k.id,()->new BlockItem(PROTECTIONS.get(k).get(),new Item.Properties())));
    }}
    public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> PROTECTION_ENTITY=ENTITIES.register("protection_device",()->BlockEntityType.Builder.of(CabinetViewFactory::protectionEntity,PROTECTIONS.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    static final java.util.Map<CabinetLayout,RegistryObject<IndustrialCabinetSection>> CABINET_SECTIONS=new java.util.EnumMap<>(CabinetLayout.class);
    static {for(var k:CabinetLayout.values())CABINET_SECTIONS.put(k,BLOCKS.register(k.id+"_industrial_section",()->new IndustrialCabinetSection(BlockBehaviour.Properties.of().strength(4).noOcclusion(),k)));}
    public static final RegistryObject<IedDeviceBlock> TESLA=BLOCKS.register("tesla_controller",()->TeslaViewFactory.block(BlockBehaviour.Properties.of().strength(4).noOcclusion()));
    public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> TESLA_ENTITY=ENTITIES.register("tesla_controller",()->BlockEntityType.Builder.of(TeslaViewFactory::entity,TESLA.get()).build(null));
    static final java.util.Map<TeslaModuleBlock.Role,RegistryObject<TeslaModuleBlock>> TESLA_MODULES=new java.util.EnumMap<>(TeslaModuleBlock.Role.class);
    static {
      GRID_ITEMS.put("tesla_controller",ITEMS.register("tesla_controller",()->new BlockItem(TESLA.get(),new Item.Properties())));
      for(var role:TeslaModuleBlock.Role.values()){
        String id="tesla_"+role.name().toLowerCase(java.util.Locale.ROOT);
        TESLA_MODULES.put(role,BLOCKS.register(id,()->new TeslaModuleBlock(BlockBehaviour.Properties.of().strength(4).noOcclusion(),role)));
        GRID_ITEMS.put(id,ITEMS.register(id,()->new BlockItem(TESLA_MODULES.get(role).get(),new Item.Properties())));
      }
    }
    public static final java.util.Map<io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidMaterial,RegistryObject<Item>> LEAD_MATERIALS=new java.util.EnumMap<>(io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidMaterial.class);
    static {for(var m:io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidMaterial.values())LEAD_MATERIALS.put(m,ITEMS.register(m.id,()->new Item(new Item.Properties())));}
    public static final java.util.Map<io.github.jvfl2006.industrialelectrodynamics.battery.BatteryChemistry,RegistryObject<Item>> SEALED_CELLS=new java.util.EnumMap<>(io.github.jvfl2006.industrialelectrodynamics.battery.BatteryChemistry.class);
    static {for(var c:io.github.jvfl2006.industrialelectrodynamics.battery.BatteryChemistry.values())if(c!=io.github.jvfl2006.industrialelectrodynamics.battery.BatteryChemistry.LEAD_AGM)
        SEALED_CELLS.put(c,ITEMS.register("sealed_cell_"+c.name().toLowerCase(java.util.Locale.ROOT),()->new Item(new Item.Properties())));}
    public static final RegistryObject<Item> CELL_INSULATION=ITEMS.register("cell_insulation_stock",()->new Item(new Item.Properties()));
    public static final RegistryObject<Item> CELL_SUPPORT=ITEMS.register("cell_support_stock",()->new Item(new Item.Properties()));
    public static final RegistryObject<Item> CELL_BMS=ITEMS.register("cell_bms_module",()->new Item(new Item.Properties()));
    static Item[] cellMaterials(io.github.jvfl2006.industrialelectrodynamics.battery.BatteryChemistry c){
        return new Item[]{SEALED_CELLS.get(c).get(),LEAD_MATERIALS.get(io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidMaterial.COPPER).get(),CELL_INSULATION.get(),CELL_SUPPORT.get()};
    }
    static final java.util.Map<HvdcRating,RegistryObject<NativeHvdcBlock>> HVDC=new java.util.EnumMap<>(HvdcRating.class);
    static final java.util.Map<HvdcModuleBlock.Role,RegistryObject<HvdcModuleBlock>> HVDC_MODULES=new java.util.EnumMap<>(HvdcModuleBlock.Role.class);
    static {
        for(var r:HvdcRating.values()){HVDC.put(r,BLOCKS.register(r.id,()->new NativeHvdcBlock(BlockBehaviour.Properties.of().strength(5).noOcclusion(),r)));ITEMS.register(r.id,()->new BlockItem(HVDC.get(r).get(),new Item.Properties()));}
        for(var r:HvdcModuleBlock.Role.values()){HVDC_MODULES.put(r,BLOCKS.register(r.id,()->new HvdcModuleBlock(BlockBehaviour.Properties.of().strength(5).noOcclusion(),r)));ITEMS.register(r.id,()->new BlockItem(HVDC_MODULES.get(r).get(),new Item.Properties()));}
    }
    static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> HVDC_ENTITY=ENTITIES.register("hvdc_controller",()->BlockEntityType.Builder.<IedDeviceBlockEntity>of(NativeHvdcEntity::new,HVDC.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    static { GeneratorRegistry.register(); MechanicalRegistry.register(); LeviathanRegistry.register(); }
    // Catalog order is independent of item registry order; retain both original tab IDs.
    static {for(var section:CreativeCatalog.Section.values())if(section!=CreativeCatalog.Section.URBAN&&section!=CreativeCatalog.Section.HBM)
        ITEMS.register("handbook_"+section.id,()->new EngineeringHandbookItem(section));
    }
    private static RegistryObject<Item> creativeItem(String id) {
        return ITEMS.getEntries().stream().filter(i->i.getId().getPath().equals(id)).findFirst()
            .orElseThrow(()->new IllegalStateException("Unknown IED creative item: "+id));
    }
    private static RegistryObject<CreativeModeTab> creativeTab(CreativeCatalog.Section section, CreativeCatalog.Section previous) {
        return TABS.register(section.id, () -> {
            var builder=CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.industrialelectrodynamics."+section.id).withStyle(style->style.withColor(section.color)))
                .icon(()->new ItemStack(creativeItem(section.icon).get()))
                .displayItems((params,out)->{
                    CreativeCatalog.validate(ITEMS.getEntries().stream().map(i->i.getId().getPath()).toList());
                    for(String id:CreativeCatalog.items(section))if(!CreativeCatalog.retired(id))out.accept(creativeItem(id).get());
                    // Show the original HBM items, without registering copies or requiring HBM.
                    if(section==CreativeCatalog.Section.HBM) {
                        for(String path:java.util.List.of(
                            "radio_torch_sender", "radio_torch_receiver", "radio_torch_reader", "radio_torch_controller", "radio_torch_logic", "radio_torch_counter",
                            "rbmk_display_blank", "rbmk_gauge", "rbmk_graph", "rbmk_numitron", "rbmk_indicator", "rbmk_key_pad", "rbmk_lever", "rbmk_display",
                            "rtty_designator", "rtty_pager", "radio_telex", "radio_autocal")) {
                            var key=new net.minecraft.resources.ResourceLocation("hbm_m",path);
                            if(ForgeRegistries.ITEMS.containsKey(key)) {
                                Item item=ForgeRegistries.ITEMS.getValue(key);
                                if(item!=null&&item!=net.minecraft.world.item.Items.AIR)
                                    out.accept(new ItemStack(item),CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
                            }
                        }
                    }
                });
            if(previous!=null)builder.withTabsAfter(new net.minecraft.resources.ResourceLocation(IndustrialElectrodynamics.MOD_ID,previous.id));
            return builder.build();
        });
    }
    public static final RegistryObject<CreativeModeTab> LAB_TAB=creativeTab(CreativeCatalog.Section.LABORATORY,null);
    public static final RegistryObject<CreativeModeTab> HBM_TAB=creativeTab(CreativeCatalog.Section.HBM,CreativeCatalog.Section.LABORATORY);
    public static final RegistryObject<CreativeModeTab> GENERATION_TAB=creativeTab(CreativeCatalog.Section.GENERATION,CreativeCatalog.Section.HBM);
    public static final RegistryObject<CreativeModeTab> TRANSFORMERS_TAB=creativeTab(CreativeCatalog.Section.TRANSFORMERS,CreativeCatalog.Section.GENERATION);
    public static final RegistryObject<CreativeModeTab> CONVERSION_TAB=creativeTab(CreativeCatalog.Section.CONVERSION,CreativeCatalog.Section.TRANSFORMERS);
    public static final RegistryObject<CreativeModeTab> STORAGE_TAB=creativeTab(CreativeCatalog.Section.STORAGE,CreativeCatalog.Section.CONVERSION);
    public static final RegistryObject<CreativeModeTab> COMPONENTS_TAB=creativeTab(CreativeCatalog.Section.COMPONENTS,CreativeCatalog.Section.STORAGE);
    public static final RegistryObject<CreativeModeTab> WIRING_TAB=creativeTab(CreativeCatalog.Section.WIRING,CreativeCatalog.Section.COMPONENTS);
    public static final RegistryObject<CreativeModeTab> GRID_TAB=creativeTab(CreativeCatalog.Section.INFRASTRUCTURE,CreativeCatalog.Section.WIRING);
    public static final RegistryObject<CreativeModeTab> URBAN_TAB=creativeTab(CreativeCatalog.Section.URBAN,CreativeCatalog.Section.INFRASTRUCTURE);
    public static final RegistryObject<CreativeModeTab> PROTECTION_TAB=creativeTab(CreativeCatalog.Section.PROTECTION,CreativeCatalog.Section.URBAN);
    public static final RegistryObject<CreativeModeTab> AUTOMATION_TAB=creativeTab(CreativeCatalog.Section.AUTOMATION,CreativeCatalog.Section.PROTECTION);
    public static final RegistryObject<CreativeModeTab> TOOLS_TAB=creativeTab(CreativeCatalog.Section.TOOLS,CreativeCatalog.Section.AUTOMATION);
    private LabRegistry() {}
}
