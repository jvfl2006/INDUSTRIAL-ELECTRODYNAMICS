import pathlib, subprocess, sys, zipfile, json
root=pathlib.Path(__file__).resolve().parent.parent
base='ccb4cbce800e8fa43852edefad6691d9fa1a42b8'
pkg='io/github/jvfl2006/industrialelectrodynamics/'
src='src/main/java/'+pkg
added=('NativeTeslaRF','NativeMetalContacts','NativeWorldConductors','NativeDM300Runtime','NativeWorldEffects','NativeCableClientSmoke','NativeCableRenderFixture','mixin/LegacyJunctionRetirementMixin','NativeCableJunction','NativeCableSplit','NativeCableRoute','LegacyRoutedGeometry','NativeIndustrialCableItem','NativeWindingTopology','NativeSupervisorStructure','NativeLinkedCoilBlock','NativeLinkedCoilEntity','NativeSupervisorBlock','NativeSupervisorEntity','WindingViewFactory','CoilGeometry','NativeTransformerConductorBlock','NativeTransformerConductorEntity','TransformerConductorGeometry','TransformerConductorViewFactory','EmbeddedSupervisorDevice','EmbeddedSaturableCoreWire','NativeTeslaBlock','NativeTeslaEntity','TeslaGeometry','TeslaViewFactory','NativeTransformerBlock','NativeTransformerEntity','TransformerViewFactory','TransformerGeometry','NativeTransformerStructure','NativeGridBlock','NativeGridEntity','GridViewFactory','GridGeometry','EquipmentMotionProperties','NativePhaseBlock','NativeConverterBlock','NativeProtectionBlock','NativeCabinetEntity','CabinetViewFactory','CabinetGeometry','NativeLabDeviceBlock','NativeLabDeviceEntity','LabDeviceViewFactory','LabDeviceGeometry','ResistorVisualProperties','NativeLeadChargerBlock','NativeLeadChargerEntity','LeadChargerViewFactory','LeadChargerGeometry','EmbeddedLiveMna','mixin/EmbeddedJavaBackendMixin','mixin/EmbeddedDefaultMnaMixin','EmbeddedTopologyAudit','WorldTopologySavedData','WorldTopologyRuntime','visual/CableCurve','IedTerminalBox','LegacyTerminalAdapter','PhysicalCableSnapshot','IedElectricBlock','IedHorizontalElectricBlock','IedElectricBlockEntity','IedElectricBehaviour','IedTerminalCollection','IedCablePlacement','physics/CablePlacementPlan','ConnectionIndex','IedCableEntities','IedHangingCableEntity','IedCableClientRegistration','visual/CableMeshRenderer','visual/IedHangingCableRenderer','CableInventory','CableEntityFrame','CableEntityNetwork','CableEntityClient','physics/LoadedCableThermal','CableSavedState','physics/CableCut','EmbeddedMigrationCheckpoint','LeadChargerModel','LeadChargerCircuit','EmbeddedLeadChargerCircuit','EmbeddedChargerOutputWire','GroundElectrodeState','NativeEarthTopology','AirSwitchGeometry','TeslaInputModel','EmbeddedTeslaInputWire','TeslaGridModel','PersistentTeslaDevice','EmbeddedTeslaDevice','ArcChannelModel','EmbeddedArcChannelWire','ContactEnergyModel','EmbeddedContactWire','EmbeddedTransientEffects','NativeVoltageSweep','NativeEffectGeometry','EmbeddedDM300Probe','DM300Readout','EmbeddedDM300Session','FixedMeterModel','NativeCableMaterial','NativeCableViewState','NativeCableViewOwner','NativeHangingCableEntity','visual/NativeHangingCableRenderer','NativeCableInstallation','LegacyCableInstallationCapture','ExclusiveGridAuthority','NativeAuthorityJournal','NativeAuthorityRuntime','NativeAuthorityReadAccess','NativeAuthoritySmokeFixture','NativeAuthoritySavedData','NativeCablePlacement','DeviceIdentity','NativeDeviceViewOwner','DeviceStateCapture','LegacyAuthorityBridge','IedTerminalProvider','AuthorityCompatibility','NativePanelDispatch','NativePanelStamp','IedDeviceBlock','IedDeviceBlockEntity','NativeDeviceRemoval','NativePreviewPolicy','NativeFreshAuthorityFixture','IedCableItemFactories','LegacyTopologyObserver','NativeRetiredMaster','NativeTerminalResolver','IedHorizontalDeviceBlock','SourceBlockGeometry','IedSourceControl','SourceStateCodec','NativeProgrammableSourceBlock','NativeProgrammableSourceEntity','SourceViewFactory','IedLargeEquipmentSection','BatteryVisualProperties','NativeLoadedWorld')
modified=('EarthNetwork','ConductiveStructure','DM300LeadRenderer','EmbeddedCableThermal','physics/CableProfile','physics/RemoteCableThermal','physics/CableInsulationState','IndustrialPartBlock','WindingRenderer','TeslaStructure','ProtectionLinkItem','MechanicalRenderers','EmbeddedProtectionModel','EmbeddedSolverCommands','EmbeddedPermanentGrid','EmbeddedWorldBridge','EmbeddedWorldCommands','EmbeddedGridSavedData','PersistentGridRuntime','mixin/PersistentWorldNetworksMixin','visual/CableVisual','mixin/CableVisualPartMixin','ProgrammableSourceBlock','LabDeviceBlock','TransformerBlock','GridBlock','LeadChargerBlock','ConverterBlock','TeslaBlock','SupervisorBlock','PhaseBlock','ProtectionBlock','LinkedCoilBlock','TransformerConductorBlock','PortGeometry','visual/CableVisualPart','WorldDischargeEngine','ProgrammableSourceEntity','LabDeviceEntity','TransformerEntity','GridEntity','LeadChargerEntity','ConverterEntity','TeslaEntity','SupervisorEntity','PhaseEntity','ProtectionEntity','LinkedCoilEntity','TransformerConductorEntity','mixin/PersistentElectricBehaviourMixin','PersistentGridFootprint','EmbeddedWorldSnapshot','LargeEquipmentLayout','LargeEquipmentSection','BatteryCaseBlock','ResistorBlock','IndustrialElectrodynamics','visual/CableVisualClient','mixin/IndustrialCableMixin','EmbeddedPersistentGridDevice','PersistentGridDevice','DeviceObservationMapper','PowerGridReadAccess','physics/LeadChargerControl','PersistentGridSeriesDevice','EmbeddedPersistentGridSeriesDevice','TeslaInputWire','physics/TeslaController','ArcChannelWire','ConventionalContacts','DischargeConductors','HighVoltageWorld','DM300Runtime','LabKind','DM300Item','PersistentCablePart','mixin/PersistentCablePartMixin','IndustrialCableRuntime','ElectricalContactEngine','PanelData','LabNetwork','CabinetAssembly','LabRegistry','IndustrialCabinetSection','ConverterCabinetPart','LabCommands','LargeEquipmentAssembly')
def git(*args):return subprocess.check_output(['git','-C',str(root),*args])
if len(sys.argv)==1:
    git('diff','--exit-code',base,'HEAD','--','solver-lab','build.gradle','gradle')
    rows=git('diff','--name-status',base,'HEAD','--','src/main/java').decode().splitlines()
    assert set(rows)=={'A\t'+src+n+'.java' for n in added}|{'M\t'+src+n+'.java' for n in modified},rows
    resources=git('diff','--name-only',base,'HEAD','--','src/main/resources').decode().splitlines()
    assert resources==['src/main/resources/industrialelectrodynamics.mixins.json'],resources
    old=json.loads(git('show',base+':src/main/resources/industrialelectrodynamics.mixins.json'))
    new=json.loads((root/'src/main/resources/industrialelectrodynamics.mixins.json').read_text())
    assert 'System.getProperty("ied.embeddedLiveJava", "true")' in (root/src/'EmbeddedLiveMna.java').read_text()
    for n in ('EmbeddedJavaBackendMixin','EmbeddedDefaultMnaMixin','LegacyJunctionRetirementMixin'):new['mixins'].remove(n)
    old['mixins'].remove('PersistentElectricBehaviourMixin')
    assert old==new
    print('Equipment geometry ports and lifecycle adapters scoped; original textures, electrical models and solver source unchanged.')
else:
    with zipfile.ZipFile(sys.argv[1]) as z:
        for n in added:assert pkg+n+'.class' in z.namelist(),n
        for n in ('NativeCableMaterial','NativeCableViewState','NativeCableViewOwner','NativeCableViewOwner$Lease','NativeHangingCableEntity','NativeCableInstallation','visual/NativeHangingCableRenderer'):
            assert b'org/patryk3211/powergrid' not in z.read(pkg+n+'.class'),n
        assert pkg+'EmbeddedPermanentGrid$CableReading.class' in z.namelist()
        assert pkg+'EmbeddedGridSavedData$ViewLease.class' in z.namelist()
        mixins=json.loads(z.read('industrialelectrodynamics.mixins.json'))['mixins']
        for n in ('EmbeddedJavaBackendMixin','EmbeddedDefaultMnaMixin','LegacyJunctionRetirementMixin'):assert n in mixins
        assert 'PersistentElectricBehaviourMixin' not in mixins
        assert b'IedElectricBehaviour' in z.read(pkg+'IedElectricBlockEntity.class')
        assert pkg+'WorldTopologySavedData$Graph.class' in z.namelist()
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'visual/CableVisual.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'visual/CableCurve.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'IedTerminalBox.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'IedTerminalCollection.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'LargeEquipmentLayout.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'PortGeometry.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'PhysicalCableSnapshot.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'physics/CablePlacementPlan.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'PanelData.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'NativeCablePlacement.class')
        assert b'NativeCablePlacement' in z.read(pkg+'IedCablePlacement.class')
        for n in ('NativeTerminalResolver','NativeCablePlacement','IedHorizontalDeviceBlock','SourceBlockGeometry','IedSourceControl','SourceStateCodec','NativeProgrammableSourceBlock','NativeProgrammableSourceEntity','SourceViewFactory'):
            for marker in (b'org/patryk3211/powergrid',b'IedElectricBlock',b'IndustrialCableItem'):
                assert marker not in z.read(pkg+n+'.class'),(n,marker)
        for n in ('NativeRetiredMaster','IedCableItemFactories','LabRegistry','WorldTopologyRuntime','NativeFreshAuthorityFixture','CabinetAssembly','NativePreviewPolicy','NativeDeviceRemoval','IedDeviceBlock','IedDeviceBlockEntity','NativePanelStamp','NativePanelDispatch','AuthorityCompatibility','AuthorityCompatibility$1','IedTerminalProvider','NativeAuthorityRuntime','DeviceIdentity','DeviceStateCapture','NativeDeviceViewOwner','NativeDeviceViewOwner$View','NativeDeviceViewOwner$Binding'):
            assert b'org/patryk3211/powergrid' not in z.read(pkg+n+'.class'),n
        assert b'IedCablePlacement' in z.read(pkg+'IedElectricBlock.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'ConnectionIndex.class')
        assert b'IedHangingCableEntity' in z.read(pkg+'IedCablePlacement.class')
        assert b'IedCableEntities' in z.read(pkg+'IndustrialElectrodynamics.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'CableInventory.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'visual/CableMeshRenderer.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'visual/CableVisualClient.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'CableEntityFrame.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'CableEntityNetwork.class')
        assert b'CableEntityNetwork' in z.read(pkg+'IedHangingCableEntity.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'physics/LoadedCableThermal.class')
        assert b'LoadedCableThermal' in z.read(pkg+'mixin/IndustrialCableMixin.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'CableSavedState.class')
        assert b'CableSavedState' in z.read(pkg+'IedHangingCableEntity.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'physics/CableCut.class')
        assert b'physics/CableCut' in z.read(pkg+'IedHangingCableEntity.class')
        assert b'org/patryk3211/powergrid' not in z.read(pkg+'EmbeddedMigrationCheckpoint.class')
        for name in ('LeadChargerModel','EmbeddedLeadChargerCircuit','EmbeddedChargerOutputWire'):assert b'org/patryk3211/powergrid' not in z.read(pkg+name+'.class')
        for name in ('GroundElectrodeState','NativeEarthTopology'):assert b'org/patryk3211/powergrid' not in z.read(pkg+name+'.class')
        for name in ('ArcChannelModel','EmbeddedArcChannelWire','ContactEnergyModel','EmbeddedContactWire','EmbeddedTransientEffects'):assert b'org/patryk3211/powergrid' not in z.read(pkg+name+'.class')
        for name in ('EmbeddedDM300Probe','EmbeddedDM300Probe$Branch','DM300Readout','EmbeddedDM300Session','FixedMeterModel'):assert b'org/patryk3211/powergrid' not in z.read(pkg+name+'.class')
        for n in ('IedLargeEquipmentSection','BatteryVisualProperties','NativeLoadedWorld'):
            assert b'org/patryk3211/powergrid' not in z.read(pkg+n+'.class'),n
            assert b'PersistentGridRuntime' not in z.read(pkg+n+'.class'),n
        assert b'LegacyAuthorityBridge' not in z.read(pkg+'NativeAuthorityRuntime.class')
        assert b'NativeAuthoritySmokeFixture' not in z.read(pkg+'NativeAuthorityRuntime.class')
        for n in ('DeviceIdentity','DeviceStateCapture','IedDeviceBlockEntity'):
            for family in ('ProgrammableSourceEntity','LabDeviceEntity','TransformerEntity','TeslaEntity','GridEntity','LeadChargerEntity','ConverterEntity','PhaseEntity','ProtectionEntity','IedElectricBlockEntity'):
                assert family.encode() not in z.read(pkg+n+'.class'),(n,family)
        for n in ('NativeAuthorityRuntime','NativeAuthoritySavedData','NativePanelDispatch','IedDeviceBlock','IedDeviceBlockEntity'):
            assert b'IedElectricBlockEntity' not in z.read(pkg+n+'.class'),n
        # The shared A-side runtime must not require the legacy adapter class
        # hierarchy. Old adapters remain packaged until their B/C/D callers migrate.
        native_a=('NativeCableJunction','NativeCableSplit','CableFrameReceiver','NativeCableRoute','NativeIndustrialCableItem','NativeCableViewOwner','NativeHangingCableEntity','IedCableItemFactories','NativeWindingTopology','NativeSupervisorStructure','NativeLinkedCoilBlock','NativeLinkedCoilEntity','NativeSupervisorBlock','NativeSupervisorEntity','WindingViewFactory','CoilGeometry','NativeTransformerConductorBlock','NativeTransformerConductorEntity','TransformerConductorGeometry','TransformerConductorViewFactory','EmbeddedSupervisorDevice','EmbeddedSaturableCoreWire','NativeTeslaBlock','NativeTeslaEntity','TeslaGeometry','TeslaViewFactory','NativeTransformerBlock','NativeTransformerEntity','TransformerViewFactory','TransformerGeometry','NativeTransformerStructure','NativeGridBlock','NativeGridEntity','GridViewFactory','GridGeometry','EquipmentMotionProperties','NativePhaseBlock','NativeConverterBlock','NativeProtectionBlock','NativeCabinetEntity','CabinetViewFactory','CabinetGeometry','NativeLabDeviceBlock','NativeLabDeviceBlock$Large','NativeLabDeviceBlock$Resistor','NativeLabDeviceBlock$BatteryCase','NativeLabDeviceEntity','LabDeviceViewFactory','LabDeviceGeometry','ResistorVisualProperties','NativeLeadChargerBlock','NativeLeadChargerEntity','LeadChargerViewFactory','LeadChargerGeometry','IedDeviceBlock','IedDeviceBlockEntity','IedHorizontalDeviceBlock','IedLargeEquipmentSection','BatteryVisualProperties','NativeLoadedWorld','NativeAuthorityRuntime','NativeAuthoritySavedData','NativeDeviceViewOwner','NativePanelDispatch','NativePanelStamp','NativeTerminalResolver','NativeCablePlacement','DeviceIdentity','DeviceStateCapture','AuthorityCompatibility','NativePreviewPolicy','SourceViewFactory','SourceBlockGeometry','SourceStateCodec','NativeProgrammableSourceBlock','NativeProgrammableSourceEntity')
        for n in native_a:
            binary=z.read(pkg+n+'.class')
            for marker in ('org/patryk3211/powergrid',pkg+'IedElectricBlock',pkg+'IedElectricBlockEntity',pkg+'IedElectricBehaviour',pkg+'LegacyAuthorityBridge',pkg+'PersistentGridRuntime',pkg+'IndustrialCableItem'):
                assert marker.encode() not in binary,(n,marker)
        for n in ('NativeTeslaRF','NativeMetalContacts','NativeWorldConductors','NativeDM300Runtime','NativeWorldEffects'):
            assert b'org/patryk3211/powergrid' not in z.read(pkg+n+'.class'),n
        print('IED cable lifecycle, electrical effects and native instruments packaged; native A boundary has no direct legacy adapter class references.')
