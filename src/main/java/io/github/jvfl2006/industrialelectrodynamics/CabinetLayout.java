package io.github.jvfl2006.industrialelectrodynamics;

enum CabinetLayout {
    SOURCE("three_phase_test_source",2,2),
    LINE("three_phase_line",2,1),
    BREAKER("three_phase_breaker",2,2),
    RCD4("residual_current_breaker_4p",1,2),
    THERMAL("thermal_overload_relay",1,2),
    PHASE("phase_monitor_relay",1,2);
    final String id;final int width,height;
    CabinetLayout(String id,int width,int height){this.id=id;this.width=width;this.height=height;}
    int cells(){return width*height;}
    static CabinetLayout of(PhaseKind k){return switch(k){case SOURCE->SOURCE;case LINE->LINE;case BREAKER->BREAKER;default->null;};}
    static CabinetLayout of(ProtectionKind k){return switch(k){case RCD4->RCD4;case THERMAL->THERMAL;case PHASE->PHASE;default->null;};}
}
