package io.github.jvfl2006.industrialelectrodynamics;
/** Envelope of an industrial machine, not electrical rating or arbitrary render scaling. */
enum CabinetLayout {
    SOURCE("three_phase_test_source",3,3,2),
    LINE("three_phase_line",2,2,1),
    BREAKER("three_phase_breaker",3,3,2),
    RCD4("residual_current_breaker_4p",1,2,1),
    THERMAL("thermal_overload_relay",2,2,1),
    PHASE("phase_monitor_relay",1,2,1),
    RECTIFIER("rectifier_three_phase",3,3,2),
    INVERTER("inverter_three_phase",3,3,2);
    final String id;final int width,height,depth;
    CabinetLayout(String id,int width,int height,int depth){this.id=id;this.width=width;this.height=height;this.depth=depth;}
    int cells(){return width*height*depth;}
    int x(int i){return i%width;}
    int y(int i){return i/(width*depth);}
    int z(int i){return i/width%depth;}
    static CabinetLayout of(PhaseKind k){return switch(k){case SOURCE->SOURCE;case LINE->LINE;case BREAKER->BREAKER;default->null;};}
    static CabinetLayout of(ProtectionKind k){return switch(k){case RCD4->RCD4;case THERMAL->THERMAL;case PHASE->PHASE;default->null;};}
    static CabinetLayout of(ConverterKind k){return switch(k){case RECTIFIER_THREE->RECTIFIER;case INVERTER_THREE->INVERTER;default->null;};}
}
