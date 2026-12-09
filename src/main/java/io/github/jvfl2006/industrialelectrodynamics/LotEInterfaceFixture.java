package io.github.jvfl2006.industrialelectrodynamics;

/** Shared interface audit manifest. Only used in the disposable graphical fixture. */
final class LotEInterfaceFixture {
    record Entry(String id,String screen){}
    static final Entry[] ENTRIES={
        new Entry("programmable_source","LabScreen"),
        new Entry("resistor_bench","LabScreen"),
        new Entry("industrial_capacitor","LabScreen"),
        new Entry("industrial_reactor","LabScreen"),
        new Entry("multimeter","LabScreen"),
        new Entry("ammeter","LabScreen"),
        new Entry("oscilloscope","LabScreen"),
        new Entry("battery_core_test","BatteryTestScreen"),
        new Entry("lead_battery_compact","LeadAcidScreen"),
        new Entry("cell_battery_lfp_compact","CellPackScreen"),
        new Entry("lead_acid_charger","LeadChargerScreen"),
        new Entry("cell_charger_bench","CellChargerScreen"),
        new Entry("transformer_compact","TransformerScreen"),
        new Entry("tesla_controller","TeslaScreen"),
        new Entry("rectifier_single_phase","ConverterScreen"),
        new Entry("sync_check_breaker_mv","SynchronizerScreen"),
        new Entry("mechanical_governor","GovernorScreen"),
        new Entry("generator_ac_pickup_single","AcGeneratorScreen"),
        new Entry("hv_breaker","GridScreen"),
        new Entry("residual_current_breaker_2p","ProtectionScreen"),
        new Entry("module_base","IndustrialPartScreen")
    };
    private LotEInterfaceFixture(){}
}
