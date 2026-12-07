package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.ProtectionLogic.Mode;

enum ProtectionKind {
    BREAKER("thermal_magnetic_breaker",2,Mode.BREAKER,100),
    RCD2("residual_current_breaker_2p",2,Mode.DIFFERENTIAL,100),
    RCD4("residual_current_breaker_4p",4,Mode.DIFFERENTIAL,160),
    VOLTAGE("voltage_protection_relay",2,Mode.VOLTAGE,100),
    THERMAL("thermal_overload_relay",3,Mode.THERMAL,160),
    PHASE("phase_monitor_relay",4,Mode.PHASE,160),
    SURGE("surge_protection_device",0,null,0),
    SYNC("sync_check_breaker_mv",3,null,1000);
    final String id;final int poles;final Mode mode;final double rating;
    ProtectionKind(String id,int poles,Mode mode,double rating){this.id=id;this.poles=poles;this.mode=mode;this.rating=rating;}
    boolean surge(){return this==SURGE;}
    int terminals(){return surge()?2:poles*2;}
    int x(int pole){return poles==4?2+4*pole:poles==3?3+5*pole:4+8*pole;}
}
