package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(IndustrialElectrodynamics.MOD_ID)
public final class IndustrialElectrodynamics {
    public static final String MOD_ID = "industrialelectrodynamics";
    private static final Logger LOGGER = LogUtils.getLogger();
    public IndustrialElectrodynamics() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> IedClientSettings::register);
        io.github.jvfl2006.industrialelectrodynamics.mechanics.MechanicalServerConfig.register();
        ModularPanel.init();
        ThermalMonitor.init();
        LeviathanMonitor.init();
        DeskControlBlock.init();
        ProtectionRelay.init();
        IndustrialSiren.init();
        StartupSequencer.init();
        IndustrialKeypad.init();
        ControlRoomDecor.init();
        ControlButtonBank.init();
        RotarySelectorSwitch.init();
        EmergencyScramButton.init();
        PilotStatusBank.init();
        SignalLampBlock.init();
        SecurityKeycardItem.init();
        SecurityCardReaderBlock.init();
        RbmkRodConsoleBlock.init();
        RbmkRodRotorBlock.init();
        RbmkLogPanelBlock.init();
        java.util.Objects.requireNonNull(ReactorMasterKeyItem.ITEM);
        LabRegistry.BLOCKS.register(bus);
        LabRegistry.ITEMS.register(bus);
        LabRegistry.ENTITIES.register(bus);
        IedCableEntities.TYPES.register(bus);
        LabRegistry.TABS.register(bus);
        ElectricalSounds.EVENTS.register(bus);
        GeneratorParticles.TYPES.register(bus);
        LabNetwork.init();
        IndustrialCollectorNetwork.init();
        CableEntityNetwork.init();
        DM300Network.init();
        PortableRadioNetwork.init();
        UniversalLinkNetwork.init();
        io.github.jvfl2006.industrialelectrodynamics.visual.CableVisualNetwork.init();
        bus.addListener(this::commonSetup);
        MinecraftForge.EVENT_BUS.addListener(LabCommands::register);
        LOGGER.info("Industrial Electrodynamics 0.4.0-alpha.4: continuous windings and automatic core detection");
    }
    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            LOGGER.info("IED: initializing terminal geometry after registry setup");
            SourceBlockGeometry.initialize(LabRegistry.SOURCE.get());LeadChargerGeometry.initialize(LabRegistry.LEAD_CHARGER.get());LabRegistry.CELL_CHARGERS.values().forEach(b->LeadChargerGeometry.initialize(b.get()));TeslaGeometry.initialize(LabRegistry.TESLA.get());LabRegistry.HVDC.values().forEach(r->r.get().initializeTerminals());
            SourceBlockGeometry.initialize(LabRegistry.WIDE_SOURCE.get());
            LabRegistry.DEVICES.values().forEach(b -> LabDeviceGeometry.initialize(b.get()));
            LabRegistry.URBAN_FE.get().initialize();
            LabRegistry.URBAN_BOARD.get().initialize();
            LabRegistry.URBAN_TRANSFORMERS.values().forEach(b->((UrbanPoleTransformer.BlockView)b.get()).initialize());
            TransformerGeometry.initialize(LabRegistry.TRANSFORMER.get());
            TransformerGeometry.initialize(LabRegistry.CONTROLLER.get());
            LabRegistry.GRID.forEach((k,b)->GridGeometry.initialize(b.get(),k));
            CoilGeometry.initialize(LabRegistry.LINKED_PRIMARY.get());CoilGeometry.initialize(LabRegistry.LINKED_SECONDARY.get());WindingViewFactory.supervisorGeometry(LabRegistry.SUPERVISOR.get());WindingViewFactory.supervisorGeometry(LabRegistry.HV_INDUSTRIAL_SUPERVISOR.get());WindingViewFactory.supervisorGeometry(LabRegistry.EHV_INDUSTRIAL_SUPERVISOR.get());WindingViewFactory.supervisorGeometry(LabRegistry.UHV_SUPERVISOR.get());WindingViewFactory.supervisorGeometry(LabRegistry.EXPERIMENTAL_SUPERVISOR.get());LabRegistry.PHASE.forEach((k,b)->CabinetGeometry.initialize(b.get(),k));LabRegistry.CONVERTERS.forEach((k,b)->CabinetGeometry.initialize(b.get(),k));LabRegistry.PROTECTIONS.forEach((k,b)->CabinetGeometry.initialize(b.get(),k));
            TransformerConductorGeometry.initialize((IedDeviceBlock)LabRegistry.PARTS.get("module_bushing").get(),true);
            TransformerConductorGeometry.initialize((IedDeviceBlock)LabRegistry.PARTS.get("module_busbar").get(),false);
            GeneratorRegistry.initGeometry();
            LOGGER.info("IED: terminal geometry ready");
        });
    }
}
