package io.github.jvfl2006.industrialelectrodynamics;
/** Envelope of an industrial machine, not electrical rating or arbitrary render scaling. */
enum CabinetLayout {
    SOURCE("three_phase_test_source",3,3,2),
    LINE("three_phase_line",2,2,1),
    BREAKER("three_phase_breaker",3,3,2),
    RCD4("residual_current_breaker_4p",1,2,1),
    SYNC("sync_check_breaker_mv",2,2,1),
    THERMAL("thermal_overload_relay",2,2,1),
    PHASE("phase_monitor_relay",1,2,1),
    RECTIFIER("rectifier_three_phase",3,3,2),
    INVERTER("inverter_three_phase",3,3,2),
    MV_RECTIFIER_3K3("mv_rectifier_3k3",3,3,2),
    MV_INVERTER_3K3("mv_inverter_3k3",3,3,2),
    MV_FREQUENCY_3K3("mv_frequency_3k3",3,3,2),
    MV_RECTIFIER_6K6("mv_rectifier_6k6",4,3,2),
    MV_INVERTER_6K6("mv_inverter_6k6",4,3,2),
    MV_FREQUENCY_6K6("mv_frequency_6k6",4,3,2),
    MV_RECTIFIER_13K8("mv_rectifier_13k8",5,3,2),
    MV_INVERTER_13K8("mv_inverter_13k8",5,3,2),
    MV_FREQUENCY_13K8("mv_frequency_13k8",5,3,2),
    MV_RECTIFIER_34K5("mv_rectifier_34k5",6,4,3),
    MV_INVERTER_34K5("mv_inverter_34k5",6,4,3),
    MV_FREQUENCY_34K5("mv_frequency_34k5",6,4,3),
    MV_RECTIFIER_12_3K3("mv_rectifier_12_3k3",4,3,2),
    MV_RECTIFIER_12_6K6("mv_rectifier_12_6k6",5,3,2),
    MV_RECTIFIER_12_13K8("mv_rectifier_12_13k8",6,3,2),
    MV_RECTIFIER_12_34K5("mv_rectifier_12_34k5",6,4,3),
    FREQUENCY_SINGLE_BT("frequency_converter_single",1,2,1),
    FREQUENCY_THREE_BT("frequency_converter_three",2,2,1),
    LAB_EXTENDED_RECTIFIER_SINGLE("lab_extended_rectifier_single",3,3,2),
    LAB_EXTENDED_INVERTER_SINGLE("lab_extended_inverter_single",3,3,2),
    LAB_EXTENDED_FREQUENCY_SINGLE("lab_extended_frequency_single",3,3,2),
    LAB_EXTENDED_RECTIFIER_THREE("lab_extended_rectifier_three",4,3,2),
    LAB_EXTENDED_INVERTER_THREE("lab_extended_inverter_three",4,3,2),
    LAB_EXTENDED_FREQUENCY_THREE("lab_extended_frequency_three",4,3,2);
    final String id;final int width,height,depth;
    CabinetLayout(String id,int width,int height,int depth){this.id=id;this.width=width;this.height=height;this.depth=depth;}
    int cells(){return width*height*depth;}
    int x(int i){return i%width;}
    int y(int i){return i/(width*depth);}
    int z(int i){return i/width%depth;}
    static CabinetLayout of(PhaseKind k){return switch(k){case SOURCE->SOURCE;case LINE->LINE;case BREAKER->BREAKER;default->null;};}
    static CabinetLayout of(ProtectionKind k){return switch(k){case RCD4->RCD4;case THERMAL->THERMAL;case PHASE->PHASE;case SYNC->SYNC;default->null;};}
    static CabinetLayout of(ConverterKind k){return switch(k){case RECTIFIER_THREE->RECTIFIER;case INVERTER_THREE->INVERTER;default->k.advanced()?valueOf(k.name()):null;};}
}
